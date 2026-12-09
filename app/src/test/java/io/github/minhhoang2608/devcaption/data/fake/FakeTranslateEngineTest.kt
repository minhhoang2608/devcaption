package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.PlaceholderError
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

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

  @Test
  fun failWithOfflinePackMissingThrows() = runTest {
    val e = FakeTranslateEngine()
    e.failWith(TranslateError.OfflinePackMissing)
    assertThrows<TranslateError.OfflinePackMissing> { e.translate("hi", Direction.EN_VI) }
  }

  @Test
  fun failWithEachErrorThrowsIt() = runTest {
    val errors =
      listOf(
        TranslateError.RateLimited,
        TranslateError.NoCredit,
        TranslateError.InvalidKey,
        TranslateError.Timeout,
        TranslateError.EmptyResponse,
        TranslateError.OfflinePackMissing,
        TranslateError.NetworkUnavailable,
        TranslateError.ServerError(503),
        TranslateError.PlaceholderMismatch(PlaceholderError.MISSING, 2),
      )
    for (err in errors) {
      val e = FakeTranslateEngine()
      e.failWith(err)
      val thrown = assertThrows<TranslateError> { e.translate("hi", Direction.EN_VI) }
      assertSame(err, thrown)
    }
  }

  @Test
  fun failWithNullClears() = runTest {
    val e = FakeTranslateEngine()
    e.failWith(TranslateError.Timeout)
    e.failWith(null)
    assertEquals("[VI] hi", e.translate("hi", Direction.EN_VI).text)
  }

  @Test
  fun warningIsAttached() = runTest {
    val e = FakeTranslateEngine()
    assertNull(e.translate("hi", Direction.EN_VI).warning)
    e.warning = TranslateWarning.NoKey
    assertEquals(TranslateWarning.NoKey, e.translate("hi", Direction.EN_VI).warning)
  }

  @Test
  fun e2eOfflineMagicInput() = runTest {
    val e = FakeTranslateEngine(e2eHooks = true)
    val r = e.translate("  offline-test ", Direction.EN_VI)
    assertEquals("ML Kit · offline", r.source.label)
    assertEquals("[VI] offline-test", r.text)
  }

  @Test
  fun e2ePackMissingMagicInput() = runTest {
    val e = FakeTranslateEngine(e2eHooks = true)
    assertThrows<TranslateError.OfflinePackMissing> {
      e.translate("pack-missing-test", Direction.EN_VI)
    }
  }

  @Test
  fun magicInputsInertWithoutE2eHooks() = runTest {
    val e = FakeTranslateEngine()
    val r = e.translate("offline-test", Direction.EN_VI)
    assertEquals("[VI] offline-test", r.text)
    assertEquals(TranslationSource.OPENROUTER, r.source)
    assertEquals("[VI] pack-missing-test", e.translate("pack-missing-test", Direction.EN_VI).text)
  }
}
