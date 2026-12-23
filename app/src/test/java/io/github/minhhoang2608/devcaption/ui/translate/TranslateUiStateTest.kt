package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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
  fun chipSource_showsAnEnginePickedAfterTheResult() {
    val result =
      TranslateUiState(source = TranslationSource.OPENROUTER, resultEngine = TextEngine.OPENROUTER)
    assertEquals(TranslationSource.OPENROUTER, result.chipSource)
    assertEquals(TranslationSource.MLKIT, result.copy(textEngine = TextEngine.MLKIT).chipSource)
    // OpenRouter is picked, but the app had to use ML Kit.
    assertEquals(TranslationSource.MLKIT, result.copy(source = TranslationSource.MLKIT).chipSource)
  }

  @Test
  fun bar_showsOneLine_errorFirst() {
    assertNull(TranslateUiState().bar)
    assertNull(TranslateUiState(warning = TranslateWarning.NoKey).bar)
    val limit = TranslateUiState(limitReached = true)
    assertEquals(TranslateErrorKind.RATE_LIMITED, limit.bar)
    val key = limit.copy(warning = TranslateWarning.InvalidKey)
    assertEquals(TranslateErrorKind.INVALID_KEY, key.bar)
    assertEquals(
      TranslateErrorKind.NO_MODEL,
      key.copy(warning = TranslateWarning.NoModelAvailable).bar,
    )
    assertEquals(TranslateErrorKind.NETWORK, key.copy(error = TranslateErrorKind.NETWORK).bar)
  }

  @Test
  fun offlineOnly_forcesMlKit() {
    val s = TranslateUiState(textEngine = TextEngine.OPENROUTER, offlineOnly = true)
    assertEquals(TextEngine.MLKIT, s.effectiveEngine)
    assertEquals(TranslationSource.MLKIT, s.chipSource)
  }
}
