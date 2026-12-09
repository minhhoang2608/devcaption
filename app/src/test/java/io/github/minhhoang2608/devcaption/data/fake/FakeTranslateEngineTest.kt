package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeTranslateEngineTest {
  @Test
  fun fixtures() = runTest {
    val e = FakeTranslateEngine()
    val a = e.translate("The deployment failed on staging.", Direction.EN_VI)
    assertEquals("Triển khai thất bại trên staging.", a.text)
    assertEquals("OpenRouter · free", a.source.label)
    assertEquals("The build failed.", e.translate("Bản build bị lỗi.", Direction.VI_EN).text)
  }

  @Test
  fun unknownText() = runTest {
    val e = FakeTranslateEngine()
    assertEquals("[VI] hi", e.translate("hi", Direction.EN_VI).text)
    assertEquals("[EN] xin", e.translate("xin", Direction.VI_EN).text)
  }

  @Test
  fun configurableSource() = runTest {
    val e = FakeTranslateEngine(TranslationSource.MLKIT)
    assertEquals("ML Kit · offline", e.translate("hi", Direction.EN_VI).source.label)
  }
}
