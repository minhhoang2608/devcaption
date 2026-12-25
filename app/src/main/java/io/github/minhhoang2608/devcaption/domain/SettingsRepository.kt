package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Storage of [AppSettings]. */
interface SettingsRepository {
  val settings: Flow<AppSettings>

  /** Appends [id] to the model list; blank or already present ids are ignored. */
  suspend fun addModel(id: String)

  /** Removes [id]. Returns false (and changes nothing) when unknown or the last model left. */
  suspend fun removeModel(id: String): Boolean

  /** Moves [id] one place up or down. Returns false when unknown or already at that end. */
  suspend fun moveModel(id: String, up: Boolean): Boolean

  /** Replaces the whole list (distinct, blanks dropped). An empty result is ignored. */
  suspend fun setModels(models: List<String>)

  /** Clamped to [AppSettings.CAPTION_SIZE_RANGE]. */
  suspend fun setCaptionSizeViSp(sp: Int)

  /** @throws IllegalArgumentException when [cap] is below 1. */
  suspend fun setDailyCap(cap: Int)

  suspend fun setOfflineOnly(offlineOnly: Boolean)

  /** "Giới hạn 18 lượt/phút" (see [AppSettings.perMinuteLimit]). */
  suspend fun setPerMinuteLimit(on: Boolean)

  /** "Giữ thuật ngữ": keep common IT terms in English in translations. */
  suspend fun setKeepTerms(keepTerms: Boolean)

  /** Engine for text translation, chosen on the Dịch screen. */
  suspend fun setTextEngine(engine: TextEngine)

  /** Chooses the speech engine for live captions. */
  suspend fun setSpeechSource(source: SpeechSource)

  /** "Hiện thời gian dịch" on Trực tiếp. */
  suspend fun setShowLatency(show: Boolean)

  /** Remembers the answer to the system's microphone question (see [AppSettings.micDenied]). */
  suspend fun setMicDenied(denied: Boolean)

  suspend fun setVisionAiConsent(consent: VisionAiConsent)

  suspend fun setThemeMode(mode: ThemeMode)

  /**
   * Blocking read of the stored mode, for use before the first Compose frame. Call once in
   * `onCreate`, never inside composition.
   */
  fun themeModeNow(): ThemeMode

  /** Blank is ignored. Setting the current backup as main swaps the two (see [VisionModels]). */
  suspend fun setVisionModel(id: String)

  /** Appends [id] to the vision list. False (no change) on a blank or duplicate id or 5 models. */
  suspend fun addVisionModel(id: String): Boolean

  /** Moves [id] one place up or down in the vision list. False when unknown or at that end. */
  suspend fun moveVisionModel(id: String, up: Boolean): Boolean

  /** Removes [id] from the vision list. False when unknown or the last model left. */
  suspend fun removeVisionModel(id: String): Boolean

  /** Null or blank clears the backup. Returns false (no change) when [id] equals the main model. */
  suspend fun setVisionBackupModel(id: String?): Boolean
}

/** Current value of "Giới hạn 18 lượt/phút", read at call time (never cached). */
suspend fun SettingsRepository.perMinuteLimitOn(): Boolean = settings.first().perMinuteLimit
