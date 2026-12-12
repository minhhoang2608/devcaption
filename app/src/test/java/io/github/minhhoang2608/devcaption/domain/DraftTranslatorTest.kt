package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DraftTranslatorTest {
  private fun engine(answer: () -> String) =
    object : TranslateEngine {
      override suspend fun translate(text: String, direction: Direction) =
        TranslateResult(answer(), TranslationSource.MLKIT)
    }

  @Test
  fun draftIsTheEngineTranslationIntoVietnamese() = runTest {
    assertEquals("Xin chào", EngineDraftTranslator(engine { "Xin chào" }).draft("Hello"))
  }

  @Test
  fun anEngineErrorOrBlankTextIsNoDraft() = runTest {
    assertNull(
      EngineDraftTranslator(engine { throw TranslateError.OfflinePackMissing }).draft("Hi")
    )
    assertNull(EngineDraftTranslator(engine { " " }).draft("Hi"))
  }
}
