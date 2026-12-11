package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TermSpan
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
  val highlights: List<TermSpan> = emptyList(),
  /** History item of the shown result; null when there is none to mark as favourite. */
  val historyId: Long? = null,
  val favorite: Boolean = false,
) {
  val chipSource: TranslationSource
    get() = source ?: TranslationSource.OPENROUTER

  val showSettingsAction: Boolean
    get() = error == TranslateErrorKind.PACK_MISSING

  val canTranslate: Boolean
    get() = input.isNotBlank() && !loading
}

sealed interface TranslateEvent {
  data object Copied : TranslateEvent

  data object OpenSettings : TranslateEvent
}
