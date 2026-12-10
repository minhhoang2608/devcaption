package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** The E2E magic inputs must survive the masking wrapper that AppContainer puts around the fake. */
class ProtectedTranslateEngineE2eHooksTest {
  private val engine = ProtectedTranslateEngine(FakeTranslateEngine(e2eHooks = true))

  @Test
  fun packMissingInputReachesTheFake() = runTest {
    assertThrows<TranslateError.OfflinePackMissing> {
      engine.translate(FakeTranslateEngine.PACK_MISSING_INPUT, Direction.EN_VI)
    }
  }

  @Test
  fun offlineInputReachesTheFake() = runTest {
    val r = engine.translate(FakeTranslateEngine.OFFLINE_INPUT, Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
  }
}
