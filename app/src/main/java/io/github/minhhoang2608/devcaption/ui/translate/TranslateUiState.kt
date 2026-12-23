package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday

data class TranslateUiState(
  val input: String = "",
  val result: String = "",
  val direction: Direction = Direction.EN_VI,
  val source: TranslationSource? = null,
  /** The engine that was picked when the shown result came. */
  val resultEngine: TextEngine? = null,
  val loading: Boolean = false,
  val usage: UsageToday? = null,
  val error: TranslateErrorKind? = null,
  val warning: TranslateWarning? = null,
  /** The shown result comes from ML Kit because today's OpenRouter calls are used up. */
  val limitReached: Boolean = false,
  val keepTerms: Boolean = true,
  /** Engine picked on this screen (#320). */
  val textEngine: TextEngine = TextEngine.OPENROUTER,
  /** "Chỉ dùng offline" in Cài đặt: forces ML Kit and locks the engine selector. */
  val offlineOnly: Boolean = false,
  /** History item of the shown result; null when there is none to mark as favourite. */
  val historyId: Long? = null,
  val favorite: Boolean = false,
  /** The 3 newest saved translations. */
  val recent: List<HistoryItem> = emptyList(),
  val dailyCap: Int = 1000,
) {
  val preferredEngine: TextEngine
    get() = effectiveEngine

  val sourceLabel: String?
    get() = source?.label

  val shareText: String?
    get() = result.ifEmpty { null }

  val usageUsed: Int
    get() = usage?.calls ?: 0

  val usageRemaining: Int
    get() = usage?.remaining ?: dailyCap

  val usageProgress: Float
    get() =
      if (usage == null || dailyCap <= 0) 0f
      else (usage.calls.toFloat() / dailyCap).coerceIn(0f, 1f)

  val showRecent: Boolean
    get() = input.isEmpty() && recent.isNotEmpty()

  /** The engine text translation will use: ML Kit whenever "Chỉ dùng offline" is on. */
  val effectiveEngine: TextEngine
    get() = if (offlineOnly) TextEngine.MLKIT else textEngine

  /**
   * Source of the shown result, or the engine that the next translation will use when there is no
   * result or another engine was picked since.
   */
  val chipSource: TranslationSource
    get() =
      source?.takeIf { resultEngine == null || resultEngine == effectiveEngine }
        ?: if (effectiveEngine == TextEngine.MLKIT) TranslationSource.MLKIT
        else TranslationSource.OPENROUTER

  /** The one line of the bar under the top bar: an error first, else why the result is offline. */
  val bar: TranslateErrorKind?
    get() =
      error
        ?: when (warning) {
          TranslateWarning.InvalidKey -> TranslateErrorKind.INVALID_KEY
          TranslateWarning.NoModelAvailable -> TranslateErrorKind.NO_MODEL
          // NoKey has no copy in docs/design yet.
          TranslateWarning.NoKey,
          null -> if (limitReached) TranslateErrorKind.RATE_LIMITED else null
        }

  val showSettingsAction: Boolean
    get() = error == TranslateErrorKind.PACK_MISSING

  val canTranslate: Boolean
    get() = input.isNotBlank() && !loading
}

sealed interface TranslateEvent {
  data object Copied : TranslateEvent

  data object OpenSettings : TranslateEvent

  data object ClipboardEmpty : TranslateEvent
}
