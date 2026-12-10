package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(private val dataStore: DataStore<Preferences>) :
  SettingsRepository {
  override val settings: Flow<AppSettings> =
    dataStore.data
      .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
      .map { p ->
        val d = AppSettings()
        AppSettings(
          defaultModel = p[DEFAULT_MODEL] ?: d.defaultModel,
          fallbackModels =
            p[FALLBACK_MODELS]?.let { if (it.isEmpty()) emptyList() else it.split('\n') }
              ?: d.fallbackModels,
          captionSizeViSp = p[CAPTION_VI] ?: d.captionSizeViSp,
          dailyCap = p[DAILY_CAP] ?: d.dailyCap,
          offlineOnly = p[OFFLINE_ONLY] ?: d.offlineOnly,
          keepTerms = p[KEEP_TERMS] ?: d.keepTerms,
          speechSource =
            SpeechSource.entries.firstOrNull { it.name == p[SPEECH_SOURCE] } ?: d.speechSource,
        )
      }

  override suspend fun setDefaultModel(model: String) {
    dataStore.edit { it[DEFAULT_MODEL] = model }
  }

  override suspend fun setFallbackModels(models: List<String>) {
    dataStore.edit { it[FALLBACK_MODELS] = models.joinToString("\n") }
  }

  override suspend fun setCaptionSizeViSp(sp: Int) {
    dataStore.edit { it[CAPTION_VI] = clamp(sp) }
  }

  override suspend fun setDailyCap(cap: Int) {
    require(cap >= 1) { "Daily cap must be at least 1" }
    dataStore.edit { it[DAILY_CAP] = cap }
  }

  override suspend fun setOfflineOnly(offlineOnly: Boolean) {
    dataStore.edit { it[OFFLINE_ONLY] = offlineOnly }
  }

  override suspend fun setKeepTerms(keepTerms: Boolean) {
    dataStore.edit { it[KEEP_TERMS] = keepTerms }
  }

  override suspend fun setSpeechSource(source: SpeechSource) {
    dataStore.edit { it[SPEECH_SOURCE] = source.name }
  }

  private fun clamp(sp: Int) =
    sp.coerceIn(AppSettings.CAPTION_SIZE_RANGE.first, AppSettings.CAPTION_SIZE_RANGE.last)

  private companion object {
    val DEFAULT_MODEL = stringPreferencesKey("default_model")
    val FALLBACK_MODELS = stringPreferencesKey("fallback_models")
    val CAPTION_VI = intPreferencesKey("caption_vi_sp")
    val DAILY_CAP = intPreferencesKey("daily_cap")
    val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
    val KEEP_TERMS = booleanPreferencesKey("keep_terms")
    val SPEECH_SOURCE = stringPreferencesKey("speech_source")
  }
}
