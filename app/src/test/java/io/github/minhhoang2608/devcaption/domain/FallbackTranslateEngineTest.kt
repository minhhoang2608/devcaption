package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class FallbackTranslateEngineTest {
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val limiter = FakeRateLimiter()
  private val availability = FakeModelAvailability()
  private val offline = ScriptedOfflineEngine()
  private var keys = InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k"))
  private var settings = AppSettings(models = listOf("a", "b", "c"), offlineOnly = false)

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
      availability,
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
  fun leadingLabelIsStrippedAndLabelOnlyReplyTriesNextModel() = runTest {
    val labelled: (String) -> suspend () -> TranslateResult = { text ->
      { TranslateResult(text, TranslationSource.OPENROUTER, model = "a") }
    }
    val online =
      ScriptedModelEngine(mapOf("a" to labelled("**Bản dịch:**\n\nXin chào"), "b" to ok("b")))
    assertEquals("Xin chào", engine(online).translate("hello", Direction.EN_VI).text)
    val only = ScriptedModelEngine(mapOf("a" to labelled("**Bản dịch:**"), "b" to ok("b")))
    assertEquals("vi:b", engine(only).translate("hello", Direction.EN_VI).text)
    val kept = ScriptedModelEngine(mapOf("a" to labelled("Bản dịch: x")))
    assertEquals("Bản dịch: x", engine(kept).translate("Translation: x", Direction.EN_VI).text)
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
        availability,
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
        availability,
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
        availability,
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
        availability,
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

  private suspend fun today() = usage.lastDays(clock.instant(), 1).single()

  @Test
  fun mlKitPicked_makesNoCall_recordsOfflineOnce() = runTest {
    settings = settings.copy(textEngine = TextEngine.MLKIT)
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals(null, r.warning)
    assertEquals(emptyList<String>(), online.calls)
    assertEquals(1, today().offlineCalls)
    assertEquals(0, today().llmCalls)
  }

  @Test
  fun openRouterPicked_keepsTheOnlineChain() = runTest {
    settings = settings.copy(textEngine = TextEngine.OPENROUTER)
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.OPENROUTER, r.source)
    assertEquals(listOf("a"), online.calls)
  }

  @Test
  fun offlineOnly_recordsOfflineOnce_noLlm() = runTest {
    settings = settings.copy(offlineOnly = true)
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    engine(online).translate("hi", Direction.EN_VI)
    assertEquals(1, today().offlineCalls)
    assertEquals(0, today().llmCalls)
    assertEquals(emptyList<String>(), online.calls)
  }

  @Test
  fun onlineSuccess_recordsLlmOnce_noOffline() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    engine(online).translate("hi", Direction.EN_VI)
    assertEquals(1, today().llmCalls)
    assertEquals(0, today().offlineCalls)
  }

  @Test
  fun allModels429_thenOffline_recordsEachCallAndOneOffline() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to fail(RateLimited()), "b" to fail(RateLimited())))
    engine(online).translate("hi", Direction.EN_VI)
    assertEquals(online.calls.size, today().llmCalls)
    assertEquals(2, today().llmCalls)
    assertEquals(1, today().offlineCalls)
  }

  @Test
  fun dailyCapReached_noNetwork_recordsOfflineOnly() = runTest {
    val capped = FakeUsageCounter(dailyCap = 2)
    repeat(2) { capped.record(clock.instant()) }
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    FallbackTranslateEngine(
        online,
        offline,
        FakeSettingsRepository(settings),
        keys,
        limiter,
        capped,
        clock,
        availability,
      )
      .translate("hi", Direction.EN_VI)
    val day = capped.lastDays(clock.instant(), 1).single()
    assertEquals(emptyList<String>(), online.calls)
    assertEquals(1, day.offlineCalls)
    assertEquals(2, day.llmCalls)
  }

  @Test
  fun noKey_recordsOffline() = runTest {
    keys = InMemoryKeyStore()
    engine(ScriptedModelEngine(emptyMap())).translate("hi", Direction.EN_VI)
    assertEquals(1, today().offlineCalls)
    assertEquals(0, today().llmCalls)
  }

  @Test
  fun rateLimited_recordsOffline() = runTest {
    limiter.allow = false
    engine(ScriptedModelEngine(mapOf("a" to ok("a")))).translate("hi", Direction.EN_VI)
    assertEquals(1, today().offlineCalls)
    assertEquals(0, today().llmCalls)
  }

  @Test
  fun invalidKey401_recordsOneLlmAndOneOffline() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to fail(InvalidKey()), "b" to ok("b")))
    engine(online).translate("hi", Direction.EN_VI)
    assertEquals(1, today().llmCalls)
    assertEquals(1, today().offlineCalls)
  }

  @Test
  fun offlinePackMissing_recordsNothingOffline() = runTest {
    settings = settings.copy(offlineOnly = true)
    assertThrows<TranslateError.OfflinePackMissing> {
      engine(ScriptedModelEngine(emptyMap()), ScriptedOfflineEngine(ready = false))
        .translate("hi", Direction.EN_VI)
    }
    assertEquals(0, usage.lastDays(clock.instant(), 1).sumOf { it.offlineCalls })
  }

  @Test
  fun duplicateModelsAreCalledOnce() = runTest {
    settings = settings.copy(models = listOf("a", "a"))
    val online = ScriptedModelEngine(mapOf("a" to fail(ServerError(500))))
    engine(online).translate("hi", Direction.EN_VI)
    assertEquals(listOf("a"), online.calls)
  }

  private suspend fun gone() = availability.unavailable.first()

  @Test
  fun modelNotFoundIsMarkedAndNextModelUsed() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to fail(ModelNotFound()), "b" to ok("b")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals("vi:b", r.text)
    assertEquals(setOf("a"), gone())
  }

  @Test
  fun unavailableModelIsSkippedWithoutCallOrSlot() = runTest {
    availability.markUnavailable("a")
    val online = ScriptedModelEngine(mapOf("a" to ok("a"), "b" to ok("b")))
    assertEquals("vi:b", engine(online).translate("hi", Direction.EN_VI).text)
    assertEquals(listOf("b"), online.calls)
    assertEquals(1, calls())
  }

  @Test
  fun transientErrorsDoNotMarkUnavailable() = runTest {
    val slow: suspend () -> TranslateResult = {
      delay(7_000)
      TranslateResult("late", TranslationSource.OPENROUTER)
    }
    for (first in
      listOf(fail(RateLimited()), slow, fail(ServerError(503)), fail(ServerError(400)))) {
      val online = ScriptedModelEngine(mapOf("a" to first, "b" to ok("b")))
      assertEquals("vi:b", engine(online).translate("hi", Direction.EN_VI).text)
      assertEquals(emptySet<String>(), gone())
    }
  }

  @Test
  fun everyModelUnavailableGoesOfflineWithWarningAndNoCall() = runTest {
    listOf("a", "b", "c").forEach { availability.markUnavailable(it) }
    val online = ScriptedModelEngine(mapOf("a" to ok("a")))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals(TranslateWarning.NoModelAvailable, r.warning)
    assertEquals(emptyList<String>(), online.calls)
    assertEquals(0, calls())
  }

  @Test
  fun lastModelRemovedGetsMarkedThenOfflineWithWarning() = runTest {
    settings = settings.copy(models = listOf("a"))
    val online = ScriptedModelEngine(mapOf("a" to fail(ModelNotFound())))
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslateWarning.NoModelAvailable, r.warning)
    assertEquals(setOf("a"), gone())
  }

  @Test
  fun skippedModelsDoNotUseUpAttemptBudget() = runTest {
    availability.markUnavailable("a")
    val online = ScriptedModelEngine(mapOf("b" to fail(ServerError(500)), "c" to ok("c")))
    assertEquals("vi:c", engine(online).translate("hi", Direction.EN_VI).text)
    assertEquals(listOf("b", "c"), online.calls)
  }

  @Test
  fun savedOrderIsKept() = runTest {
    settings = settings.copy(models = listOf("c", "a", "b"))
    val online = ScriptedModelEngine(mapOf("c" to ok("c"), "a" to ok("a")))
    engine(online).translate("hi", Direction.EN_VI)
    assertEquals(listOf("c"), online.calls)
  }

  @Test
  fun unexpectedEngineErrorStillReachesMlKit() = runTest {
    val online =
      ScriptedModelEngine(
        mapOf(
          "a" to { throw IllegalArgumentException("Unexpected char") },
          "b" to { throw IllegalArgumentException("Unexpected char") },
        )
      )
    val r = engine(online).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
  }

  private val chat = "Dạ, tôi đã sẵn sàng. Bạn có đoạn văn bản cần dịch không?"

  private fun reply(text: String): suspend () -> TranslateResult = {
    TranslateResult(text, TranslationSource.OPENROUTER, model = "x")
  }

  @Test
  fun chatReplyMovesToNextModel() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to reply(chat), "b" to ok("b")))
    val r = engine(online).translate("K?", Direction.EN_VI)
    assertEquals("vi:b", r.text)
    assertEquals(listOf("a", "b"), online.calls)
  }

  @Test
  fun chatRepliesFromBothModelsFallToOffline() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to reply(chat), "b" to reply(chat)))
    val r = engine(online).translate("K?", Direction.EN_VI)
    assertEquals("offline:K?", r.text)
    assertEquals(1, offline.calls)
  }

  @Test
  fun realShortTranslationIsKept() = runTest {
    val online = ScriptedModelEngine(mapOf("a" to reply("Cho lên luôn đi.")))
    val r = engine(online).translate("Ship it.", Direction.EN_VI)
    assertEquals("Cho lên luôn đi.", r.text)
    assertEquals(listOf("a"), online.calls)
  }
}
