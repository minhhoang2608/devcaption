package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
  private val state = MutableStateFlow(initial)
  override val settings: Flow<AppSettings> = state

  override suspend fun setDefaultModel(model: String) =
    state.update { it.copy(defaultModel = model) }

  override suspend fun setFallbackModels(models: List<String>) =
    state.update { it.copy(fallbackModels = models) }

  override suspend fun setCaptionSizeViSp(sp: Int) =
    state.update { it.copy(captionSizeViSp = sp.coerceIn(AppSettings.CAPTION_SIZE_RANGE)) }

  override suspend fun setDailyCap(cap: Int) {
    require(cap >= 1) { "dailyCap must be >= 1" }
    state.update { it.copy(dailyCap = cap) }
  }

  override suspend fun setOfflineOnly(offlineOnly: Boolean) =
    state.update { it.copy(offlineOnly = offlineOnly) }

  override suspend fun setKeepTerms(keepTerms: Boolean) =
    state.update { it.copy(keepTerms = keepTerms) }

  override suspend fun setSpeechSource(source: SpeechSource) =
    state.update { it.copy(speechSource = source) }
}
