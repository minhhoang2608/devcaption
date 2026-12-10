package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

/** Storage of [AppSettings]. */
interface SettingsRepository {
  val settings: Flow<AppSettings>

  suspend fun setDefaultModel(model: String)

  suspend fun setFallbackModels(models: List<String>)

  /** Clamped to [AppSettings.CAPTION_SIZE_RANGE]. */
  suspend fun setCaptionSizeViSp(sp: Int)

  /** @throws IllegalArgumentException when [cap] is below 1. */
  suspend fun setDailyCap(cap: Int)

  suspend fun setOfflineOnly(offlineOnly: Boolean)

  /** "Giữ thuật ngữ": keep common IT terms in English in translations. */
  suspend fun setKeepTerms(keepTerms: Boolean)

  /** Chooses the speech engine for live captions. */
  suspend fun setSpeechSource(source: SpeechSource)
}
