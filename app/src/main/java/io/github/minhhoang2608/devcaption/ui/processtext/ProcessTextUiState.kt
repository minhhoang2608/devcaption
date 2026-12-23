package io.github.minhhoang2608.devcaption.ui.processtext

import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind

data class ProcessTextUiState(
  val source: String = "",
  val result: TranslateResult? = null,
  val loading: Boolean = false,
  val error: TranslateErrorKind? = null,
)

sealed interface ProcessTextEvent {
  data object Copied : ProcessTextEvent

  data object OpenInApp : ProcessTextEvent
}
