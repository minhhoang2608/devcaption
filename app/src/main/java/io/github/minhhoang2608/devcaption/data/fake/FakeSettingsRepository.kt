package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ModelList
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import io.github.minhhoang2608.devcaption.domain.VisionModels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Keeps settings in memory. [saveThemeMode] lets the E2E build keep the mode over a restart. */
class FakeSettingsRepository(
  initial: AppSettings = AppSettings(),
  private val saveThemeMode: suspend (ThemeMode) -> Unit = {},
) : SettingsRepository {
  private val state = MutableStateFlow(initial)
  override val settings: Flow<AppSettings> = state

  override suspend fun addModel(id: String) =
    state.update { it.copy(models = ModelList.add(it.models, id)) }

  override suspend fun removeModel(id: String): Boolean {
    var ok = false
    state.update {
      val r = ModelList.remove(it.models, id)
      ok = r != null
      if (r == null) it else it.copy(models = r)
    }
    return ok
  }

  override suspend fun moveModel(id: String, up: Boolean): Boolean {
    var ok = false
    state.update {
      val r = ModelList.move(it.models, id, up)
      ok = r != null
      if (r == null) it else it.copy(models = r)
    }
    return ok
  }

  override suspend fun setModels(models: List<String>) =
    state.update {
      val n = ModelList.normalize(models)
      if (n.isEmpty()) it else it.copy(models = n)
    }

  override suspend fun setCaptionSizeViSp(sp: Int) =
    state.update { it.copy(captionSizeViSp = sp.coerceIn(AppSettings.CAPTION_SIZE_RANGE)) }

  override suspend fun setDailyCap(cap: Int) {
    require(cap >= 1) { "dailyCap must be >= 1" }
    state.update { it.copy(dailyCap = cap) }
  }

  override suspend fun setOfflineOnly(offlineOnly: Boolean) =
    state.update { it.copy(offlineOnly = offlineOnly) }

  override suspend fun setPerMinuteLimit(on: Boolean) =
    state.update { it.copy(perMinuteLimit = on) }

  override suspend fun setKeepTerms(keepTerms: Boolean) =
    state.update { it.copy(keepTerms = keepTerms) }

  override suspend fun setTextEngine(engine: TextEngine) =
    state.update { it.copy(textEngine = engine) }

  override suspend fun setSpeechSource(source: SpeechSource) =
    state.update { it.copy(speechSource = source) }

  override suspend fun setShowLatency(show: Boolean) = state.update { it.copy(showLatency = show) }

  override suspend fun setMicDenied(denied: Boolean) = state.update { it.copy(micDenied = denied) }

  override suspend fun setThemeMode(mode: ThemeMode) {
    state.update { it.copy(themeMode = mode) }
    saveThemeMode(mode)
  }

  override fun themeModeNow(): ThemeMode = state.value.themeMode

  override suspend fun setVisionAiConsent(consent: VisionAiConsent) =
    state.update { it.copy(visionAiConsent = consent) }

  override suspend fun setVisionModel(id: String) =
    state.update {
      val r = VisionModels.setMainIn(it.visionModels, id) ?: return@update it
      it.copy(visionModels = r)
    }

  override suspend fun setVisionBackupModel(id: String?): Boolean {
    var ok = false
    state.update {
      val r = VisionModels.setBackupIn(it.visionModels, id)
      ok = r != null
      if (r == null) it else it.copy(visionModels = r)
    }
    return ok
  }

  override suspend fun addVisionModel(id: String): Boolean {
    var ok = false
    state.update {
      val r = VisionModels.add(it.visionModels, id)
      ok = r != null
      if (r == null) it else it.copy(visionModels = r)
    }
    return ok
  }

  override suspend fun moveVisionModel(id: String, up: Boolean): Boolean {
    var ok = false
    state.update {
      val r = ModelList.move(it.visionModels, id, up)
      ok = r != null
      if (r == null) it else it.copy(visionModels = r)
    }
    return ok
  }

  override suspend fun removeVisionModel(id: String): Boolean {
    var ok = false
    state.update {
      val r = ModelList.remove(it.visionModels, id)
      ok = r != null
      if (r == null) it else it.copy(visionModels = r)
    }
    return ok
  }
}
