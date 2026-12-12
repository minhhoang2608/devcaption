package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday

data class TranslateUiState(
  val input: String = "",
  val result: String = "",
  val direction: Direction = Direction.EN_VI,
  val source: TranslationSource? = null,
  val loading: Boolean = false,
  val usage: UsageToday? = null,
  val error: TranslateErrorKind? = null,
  val warning: TranslateWarning? = null,
  val keepTerms: Boolean = true,
  /** Engine picked on this screen (#320). */
  val textEngine: TextEngine = TextEngine.OPENROUTER,
  /** "Chỉ dùng offline" in Cài đặt: forces ML Kit and locks the engine selector. */
  val offlineOnly: Boolean = false,
  /** History item of the shown result; null when there is none to mark as favourite. */
  val historyId: Long? = null,
  val favorite: Boolean = false,
) {
  /** The engine text translation will use: ML Kit whenever "Chỉ dùng offline" is on. */
  val effectiveEngine: TextEngine
    get() = if (offlineOnly) TextEngine.MLKIT else textEngine

  /** Source of the shown result, or the engine that the next translation will use. */
  val chipSource: TranslationSource
    get() =
      source
        ?: if (effectiveEngine == TextEngine.MLKIT) TranslationSource.MLKIT
        else TranslationSource.OPENROUTER

  val showSettingsAction: Boolean
    get() = error == TranslateErrorKind.PACK_MISSING

  val canTranslate: Boolean
    get() = input.isNotBlank() && !loading
}

sealed interface TranslateEvent {
  data object Copied : TranslateEvent

  data object OpenSettings : TranslateEvent
}
