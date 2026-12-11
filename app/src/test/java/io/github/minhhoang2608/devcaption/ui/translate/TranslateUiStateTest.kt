package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.TranslationSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TranslateUiStateTest {
  @Test
  fun chipSource_defaultsToOpenRouter() {
    assertEquals(TranslationSource.OPENROUTER, TranslateUiState().chipSource)
  }

  @Test
  fun chipSource_followsResultSource() {
    assertEquals(
      TranslationSource.MLKIT,
      TranslateUiState(source = TranslationSource.MLKIT).chipSource,
    )
  }
}
