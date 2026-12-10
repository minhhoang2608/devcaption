package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class FallbackTranslateEngineTest {
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val limiter = FakeRateLimiter()
  private val offline = ScriptedOfflineEngine()
  private var keys = InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k"))
  private var settings =
    AppSettings(defaultModel = "a", fallbackModels = listOf("b", "c"), offlineOnly = false)

  private fun ok(model: String): suspend () -> TranslateResult = {
    TranslateResult("vi:$model", TranslationSource.OPENROUTER, model = model)
  }

  private fun fail(e: TranslateException): suspend () -> TranslateResult = { throw e }

  private fun engine(online: ScriptedModelEngine, offlineEngine: TranslateEngine = offline) =
    FallbackTranslateEngine(
      online,
      offlineEngine,
      FakeSettingsRepository(settings),
      keys,
      limiter,
      usage,
      clock,
    )

  private suspend fun calls() = usage.usage(clock.instant()).calls

  @Test
  fun rateLimitedFirstModelFallsToSecond() = runTest {
    val online =
      ScriptedModelEngine(mapOf("a" to fail(RateLimited()), "b" to ok("b"), "c" to ok("c")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals("vi:b", r.text)
    assertEquals("OpenRouter · free", r.source.label)
    assertEquals("b", r.model)
    assertEquals(listOf("a", "b"), online.calls)
    assertEquals(2, calls())
  }

  @Test
  fun twoFailuresGoOfflineAndNeverTryThird() = runTest {
    val online =
      ScriptedModelEngine(
        mapOf("a" to fail(RateLimited()), "b" to fail(ServerError(500)), "c" to ok("c"))
      )
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals(listOf("a", "b"), online.calls)
  }

  @Test
  fun slowModelTimesOutAfterSixSecondsThenNextModel() = runTest {
    val online =
      ScriptedModelEngine(
        mapOf(
          "a" to
            {
              delay(7_000)
              TranslateResult("late", TranslationSource.OPENROUTER, model = "a")
            },
          "b" to ok("b"),
        )
      )
    assertEquals("vi:b", engine(online).translate("hi", Direction.EN_VI).text)
    assertEquals(listOf("a", "b"), online.calls)
  }

  @Test
  fun bothTimeOutGoOffline() = runTest {
    val slow: suspend () -> TranslateResult = {
      delay(7_000)
      TranslateResult("late", TranslationSource.OPENROUTER)
    }
    val online = ScriptedModelEngine(mapOf("a" to slow, "b" to slow))
    assertEquals(TranslationSource.MLKIT, engine(online).translate("hi", Direction.EN_VI).source)
  }

  @Test
  fun rateLimitDeniedMakesNoCall() = runTest {
    limiter.allow = false
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    assertEquals(TranslationSource.MLKIT, engine(online).translate("hi", Direction.EN_VI).source)
    assertEquals(emptyList<String>(), online.calls)
    assertEquals(0, calls())
  }

  @Test
  fun realLimiterAtEighteenMakesNoCall() = runTest {
    val real = SlidingWindowRateLimiter()
    repeat(18) { real.tryAcquire(clock.instant()) }
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    val e =
      FallbackTranslateEngine(
        online,
        offline,
        FakeSettingsRepository(settings),
        keys,
        real,
        usage,
        clock,
      )
    assertEquals(TranslationSource.MLKIT, e.translate("hi", Direction.EN_VI).source)
    assertEquals(emptyList<String>(), online.calls)
  }

  @Test
  fun dailyCapReachedMakesNoCall() = runTest {
    val capped = FakeUsageCounter(dailyCap = 2)
    repeat(2) { capped.record(clock.instant()) }
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    val e =
      FallbackTranslateEngine(
        online,
        offline,
        FakeSettingsRepository(settings),
        keys,
        limiter,
        capped,
        clock,
      )
    assertEquals(TranslationSource.MLKIT, e.translate("hi", Direction.EN_VI).source)
    assertEquals(emptyList<String>(), online.calls)
  }

  @Test
  fun offlineOnlyMakesNoCall() = runTest {
    settings = settings.copy(offlineOnly = true)
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals("ML Kit · offline", r.source.label)
    assertEquals(emptyList<String>(), online.calls)
  }

  @Test
  fun droppedPlaceholderTriesNextModelAndKeepsSegments() = runTest {
    val code = "`kubectl get pods`"
    val bad =
      ScriptedModelEngine(
        mapOf(
          "a" to { TranslateResult("không có chỗ giữ", TranslationSource.OPENROUTER, model = "a") },
          "b" to { TranslateResult("chạy ⟦0⟧ nhé", TranslationSource.OPENROUTER, model = "b") },
        )
      )
    val e = engine(bad)
    val protected =
      FallbackTranslateEngine(
        ProtectedModelTranslateEngine(bad),
        offline,
        FakeSettingsRepository(settings),
        keys,
        limiter,
        usage,
        clock,
      )
    val r = protected.translate("run $code now", Direction.EN_VI)
    assertEquals("chạy $code nhé", r.text)
    assertEquals(listOf("a", "b"), bad.calls)
    assertEquals(e.javaClass, protected.javaClass)
  }

  @Test
  fun bothDropPlaceholdersGoOffline() = runTest {
    val drop: suspend () -> TranslateResult = {
      TranslateResult("mất rồi", TranslationSource.OPENROUTER)
    }
    val online = ScriptedModelEngine(mapOf("a" to drop, "b" to drop))
    val e =
      FallbackTranslateEngine(
        ProtectedModelTranslateEngine(online),
        offline,
        FakeSettingsRepository(settings),
        keys,
        limiter,
        usage,
        clock,
      )
    assertEquals(TranslationSource.MLKIT, e.translate("run `ls` now", Direction.EN_VI).source)
  }

  @Test
  fun noCreditGoesOfflineAtOnceWithoutWarning() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to fail(NoCredit()), "b" to ok("b")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertNull(r.warning)
    assertEquals(listOf("a"), online.calls)
  }

  @Test
  fun invalidKeyGoesOfflineWithWarning() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to fail(InvalidKey()), "b" to ok("b")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals(TranslateWarning.InvalidKey, r.warning)
    assertEquals(listOf("a"), online.calls)
  }

  @Test
  fun noKeyGoesOfflineWithWarningAndNoCall() = runTest {
    keys = InMemoryKeyStore()
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslateWarning.NoKey, r.warning)
    assertEquals(emptyList<String>(), online.calls)
    assertEquals(0, calls())
  }

  @Test
  fun offlinePackMissingPropagates() = runTest {
    settings = settings.copy(offlineOnly = true)
    val online = ScriptedModelEngine(emptyMap())
    assertThrows<TranslateError.OfflinePackMissing> {
      engine(online, ScriptedOfflineEngine(ready = false)).translate("hi", Direction.EN_VI)
    }
  }

  @Test
  fun duplicateModelsAreCalledOnce() = runTest {
    settings = settings.copy(fallbackModels = listOf("a"))
    val online = ScriptedModelEngine(mapOf("a" to fail(ServerError(500))))
    engine(online).translate("hi", Direction.EN_VI)
    assertEquals(listOf("a"), online.calls)
  }
}
