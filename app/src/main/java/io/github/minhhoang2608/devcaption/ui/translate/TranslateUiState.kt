package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.Direction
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
) {
  val canTranslate: Boolean
    get() = input.isNotBlank() && !loading
}

sealed interface TranslateEvent {
  data object Copied : TranslateEvent
}
