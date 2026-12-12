package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.TextEngine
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

  @Test
  fun chipSource_showsPickedEngineBeforeFirstResult() {
    val s = TranslateUiState(textEngine = TextEngine.MLKIT)
    assertEquals(TranslationSource.MLKIT, s.chipSource)
    assertEquals(
      TranslationSource.OPENROUTER,
      s.copy(source = TranslationSource.OPENROUTER).chipSource,
    )
  }

  @Test
  fun offlineOnly_forcesMlKit() {
    val s = TranslateUiState(textEngine = TextEngine.OPENROUTER, offlineOnly = true)
    assertEquals(TextEngine.MLKIT, s.effectiveEngine)
    assertEquals(TranslationSource.MLKIT, s.chipSource)
  }
}
