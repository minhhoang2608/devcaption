package io.github.minhhoang2608.devcaption.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ModelList
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import io.github.minhhoang2608.devcaption.domain.VisionModels
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

class DataStoreSettingsRepository(private val dataStore: DataStore<Preferences>) :
  SettingsRepository {
  override val settings: Flow<AppSettings> =
    dataStore.data
      .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
      .map { p ->
        val d = AppSettings()
        AppSettings(
          models = resolveModels(p),
          captionSizeViSp = p[CAPTION_VI] ?: d.captionSizeViSp,
          dailyCap = p[DAILY_CAP] ?: d.dailyCap,
          offlineOnly = p[OFFLINE_ONLY] ?: d.offlineOnly,
          perMinuteLimit = p[PER_MINUTE_LIMIT] ?: d.perMinuteLimit,
          keepTerms = p[KEEP_TERMS] ?: d.keepTerms,
          speechSource =
            SpeechSource.entries.firstOrNull { it.name == p[SPEECH_SOURCE] } ?: d.speechSource,
          textEngine = TextEngine.entries.firstOrNull { it.name == p[TEXT_ENGINE] } ?: d.textEngine,
          showLatency = p[SHOW_LATENCY] ?: d.showLatency,
          micDenied = p[MIC_DENIED] ?: d.micDenied,
          visionAiConsent =
            VisionAiConsent.entries.firstOrNull { it.name == p[VISION_CONSENT] }
              ?: d.visionAiConsent,
          themeMode = ThemeMode.entries.firstOrNull { it.name == p[THEME_MODE] } ?: d.themeMode,
          visionModels = resolveVisionModels(p),
        )
      }

  /** Stored (main, backup); a missing key is the default, a stored "" backup is null. */
  private fun visionPair(p: Preferences): Pair<String, String?> {
    val main = p[VISION_MODEL]?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_VISION_MODEL
    val stored = p[VISION_BACKUP]
    val untouched =
      (p[VISION_MODEL].isNullOrBlank() || main == AppSettings.DEFAULT_VISION_MODEL) &&
        stored in AppSettings.OLD_VISION_BACKUP_MODELS
    val backup =
      if (stored == null || untouched) AppSettings.DEFAULT_VISION_BACKUP_MODEL
      else stored.takeIf { it.isNotBlank() }
    return main to backup?.takeIf { it != main }
  }

  /** The stored vision list, or the old main + backup pair migrated in the same order. */
  private fun resolveVisionModels(p: Preferences): List<String> {
    p[VISION_MODELS]?.let { stored ->
      ModelList.normalize(stored.split('\n'))
        .take(AppSettings.MAX_VISION_MODELS)
        .takeIf { it.isNotEmpty() }
        ?.let {
          return it
        }
    }
    return visionPair(p).toList().filterNotNull()
  }

  /** Persists [list] and keeps the two old keys equal to its first two entries. */
  private fun MutablePreferences.writeVisionModels(list: List<String>) {
    this[VISION_MODELS] = list.joinToString("\n")
    this[VISION_MODEL] = list.first()
    this[VISION_BACKUP] = list.getOrNull(1).orEmpty()
  }

  override suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { it[THEME_MODE] = mode.name }
  }

  override fun themeModeNow(): ThemeMode = runBlocking { settings.first().themeMode }

  override suspend fun setVisionAiConsent(consent: VisionAiConsent) {
    dataStore.edit { it[VISION_CONSENT] = consent.name }
  }

  override suspend fun setVisionModel(id: String) {
    dataStore.edit {
      val r = VisionModels.setMainIn(resolveVisionModels(it), id) ?: return@edit
      it.writeVisionModels(r)
    }
  }

  override suspend fun setVisionBackupModel(id: String?): Boolean {
    var ok = false
    dataStore.edit {
      val r = VisionModels.setBackupIn(resolveVisionModels(it), id)
      ok = r != null
      if (r != null) it.writeVisionModels(r)
    }
    return ok
  }

  override suspend fun addVisionModel(id: String): Boolean {
    var ok = false
    dataStore.edit {
      val r = VisionModels.add(resolveVisionModels(it), id)
      ok = r != null
      if (r != null) it.writeVisionModels(r)
    }
    return ok
  }

  override suspend fun moveVisionModel(id: String, up: Boolean): Boolean {
    var ok = false
    dataStore.edit {
      val r = ModelList.move(resolveVisionModels(it), id, up)
      ok = r != null
      if (r != null) it.writeVisionModels(r)
    }
    return ok
  }

  override suspend fun removeVisionModel(id: String): Boolean {
    var ok = false
    dataStore.edit {
      val r = ModelList.remove(resolveVisionModels(it), id)
      ok = r != null
      if (r != null) it.writeVisionModels(r)
    }
    return ok
  }

  override suspend fun addModel(id: String) {
    dataStore.edit { it.writeModels(ModelList.add(resolveModels(it), id)) }
  }

  override suspend fun removeModel(id: String): Boolean {
    var ok = false
    dataStore.edit {
      val r = ModelList.remove(resolveModels(it), id)
      ok = r != null
      it.writeModels(r ?: resolveModels(it))
    }
    return ok
  }

  override suspend fun moveModel(id: String, up: Boolean): Boolean {
    var ok = false
    dataStore.edit {
      val r = ModelList.move(resolveModels(it), id, up)
      ok = r != null
      it.writeModels(r ?: resolveModels(it))
    }
    return ok
  }

  override suspend fun setModels(models: List<String>) {
    val n = ModelList.normalize(models)
    if (n.isEmpty()) return
    dataStore.edit { it.writeModels(n) }
  }

  /** Persists [models] and drops the pre-#173 keys, completing the migration. */
  private fun MutablePreferences.writeModels(models: List<String>) {
    this[MODELS] = models.joinToString("\n")
    remove(DEFAULT_MODEL)
    remove(FALLBACK_MODELS)
  }

  /** The stored list, or the old default + fallbacks migrated, or the built-in default. */
  private fun resolveModels(p: Preferences): List<String> {
    p[MODELS]?.let { stored ->
      ModelList.normalize(stored.split('\n'))
        .takeIf { it.isNotEmpty() }
        ?.let {
          return it
        }
    }
    val old = listOfNotNull(p[DEFAULT_MODEL]) + (p[FALLBACK_MODELS]?.split('\n') ?: emptyList())
    return ModelList.normalize(old).ifEmpty { listOf(AppSettings.DEFAULT_MODEL) }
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

  override suspend fun setPerMinuteLimit(on: Boolean) {
    dataStore.edit { it[PER_MINUTE_LIMIT] = on }
  }

  override suspend fun setKeepTerms(keepTerms: Boolean) {
    dataStore.edit { it[KEEP_TERMS] = keepTerms }
  }

  override suspend fun setTextEngine(engine: TextEngine) {
    dataStore.edit { it[TEXT_ENGINE] = engine.name }
  }

  override suspend fun setSpeechSource(source: SpeechSource) {
    dataStore.edit { it[SPEECH_SOURCE] = source.name }
  }

  override suspend fun setShowLatency(show: Boolean) {
    dataStore.edit { it[SHOW_LATENCY] = show }
  }

  override suspend fun setMicDenied(denied: Boolean) {
    dataStore.edit { it[MIC_DENIED] = denied }
  }

  private fun clamp(sp: Int) =
    sp.coerceIn(AppSettings.CAPTION_SIZE_RANGE.first, AppSettings.CAPTION_SIZE_RANGE.last)

  private companion object {
    val MODELS = stringPreferencesKey("models")
    val DEFAULT_MODEL = stringPreferencesKey("default_model")
    val FALLBACK_MODELS = stringPreferencesKey("fallback_models")
    val CAPTION_VI = intPreferencesKey("caption_vi_sp")
    val DAILY_CAP = intPreferencesKey("daily_cap")
    val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
    val PER_MINUTE_LIMIT = booleanPreferencesKey("per_minute_limit")
    val KEEP_TERMS = booleanPreferencesKey("keep_terms")
    val SPEECH_SOURCE = stringPreferencesKey("speech_source")
    val TEXT_ENGINE = stringPreferencesKey("text_engine")
    val SHOW_LATENCY = booleanPreferencesKey("show_latency")
    val MIC_DENIED = booleanPreferencesKey("mic_denied")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val VISION_CONSENT = stringPreferencesKey("vision_ai_consent")
    val VISION_MODELS = stringPreferencesKey("vision_models")
    val VISION_MODEL = stringPreferencesKey("vision_model")
    val VISION_BACKUP = stringPreferencesKey("vision_backup_model")
  }
}
