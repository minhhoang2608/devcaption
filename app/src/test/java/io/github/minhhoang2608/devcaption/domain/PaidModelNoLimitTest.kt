package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** #715: with the per-minute switch off, a paid model takes no slot. */
class PaidModelNoLimitTest {
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val paid = "vendor/paid"
  private val free = "vendor/free:free"

  private class Online(val fail: Set<String> = emptySet()) : PromptCompletionEngine {
    val models = mutableListOf<String>()

    override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
      models += model
      if (model in fail) throw RateLimited()
      return TranslateResult("xin chào các bạn", TranslationSource.OPENROUTER, model = model)
    }
  }

  private fun translator(
    online: Online,
    limiter: RateLimiter,
    models: List<String>,
    perMinuteLimit: Boolean,
    cap: Int = 1000,
  ) =
    RealLiveTranslator(
      online,
      ScriptedOfflineEngine(),
      FakeSettingsRepository(AppSettings(models = models, perMinuteLimit = perMinuteLimit)),
      InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
      FakeGlossaryRepository(),
      FakeUsageCounter(dailyCap = cap),
      FakeModelAvailability(),
      clock,
      rateLimiter = limiter,
    )

  private fun batch(slotTaken: Boolean, engine: CaptionEngine = CaptionEngine.Llm) =
    CaptionBatch(
      0,
      CaptionFlushReason.Window,
      0,
      listOf("Let us review the deployment plan"),
      engine,
      slotTaken,
    )

  @Test
  fun paidModelNeedsNoSlotWhenSwitchOff() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online = Online()
    val r =
      translator(online, limiter, listOf(paid), false)
        .translate(batch(slotTaken = false), LiveContext())
    assertEquals(LiveSource.Online, r.source)
    assertEquals(0, limiter.attempts)
  }

  @Test
  fun freeModelFirstWithFullLimiterFallsToPaid() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online = Online()
    val r =
      translator(online, limiter, listOf(free, paid), false)
        .translate(batch(slotTaken = false, engine = CaptionEngine.Offline), LiveContext())
    assertEquals(listOf(paid), online.models)
    assertEquals(LiveSource.Online, r.source)
    assertTrue(r.warning != LiveWarning.PerMinuteLimit)
  }

  @Test
  fun freeOnlyModelsFullLimiterSwitchOffStaysOfflinePerMinuteLimit() = runTest {
    val online = Online()
    val r =
      translator(online, FakeRateLimiter(allow = false), listOf(free, "vendor/b:free"), false)
        .translate(batch(slotTaken = false, engine = CaptionEngine.Offline), LiveContext())
    assertTrue(online.models.isEmpty())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.PerMinuteLimit, r.warning)
  }

  @Test
  fun switchOnOfflineBatchNeverTriesOnline() = runTest {
    for (models in listOf(listOf(free, paid), listOf(paid, free))) {
      val online = Online()
      val r =
        translator(online, FakeRateLimiter(allow = false), models, true)
          .translate(batch(slotTaken = false, engine = CaptionEngine.Offline), LiveContext())
      assertTrue(online.models.isEmpty())
      assertEquals(LiveSource.Offline, r.source)
      assertEquals(LiveWarning.PerMinuteLimit, r.warning)
    }
  }

  @Test
  fun paidFailsThenFreeFallbackTakesASlotAndIsRefusedWhenFull() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online = Online(fail = setOf(paid))
    val r =
      translator(online, limiter, listOf(paid, free), false)
        .translate(batch(slotTaken = false), LiveContext())
    assertEquals(listOf(paid), online.models)
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(1, limiter.attempts)
    assertEquals(LiveWarning.PerMinuteLimit, r.warning)
  }

  @Test
  fun rateLimitedPaidGoesToSecondModelOnceThenStops() = runTest {
    val limiter = FakeRateLimiter()
    val online = Online(fail = setOf(paid, "vendor/paid2"))
    val r =
      translator(online, limiter, listOf(paid, "vendor/paid2", "vendor/paid3"), false)
        .translate(batch(slotTaken = false), LiveContext())
    assertEquals(listOf(paid, "vendor/paid2"), online.models)
    assertEquals(LiveSource.Offline, r.source)
  }

  @Test
  fun switchOnPaidModelWithFullLimiterGoesOffline() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online = Online()
    val r =
      translator(online, limiter, listOf(paid), true)
        .translate(batch(slotTaken = false), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.PerMinuteLimit, r.warning)
    assertTrue(online.models.isEmpty())
  }

  @Test
  fun dailyCapStopsPaidModelToo() = runTest {
    val online = Online()
    val r =
      translator(online, FakeRateLimiter(), listOf(paid), false, cap = 0)
        .translate(batch(slotTaken = false), LiveContext())
    assertEquals(LiveWarning.DailyCap, r.warning)
    assertTrue(online.models.isEmpty())
  }

  @Test
  fun queueSkipsSlotsAndFlushesEveryFinalAtOnce() {
    val limiter = SlidingWindowRateLimiter(18, Duration.ofSeconds(60))
    repeat(18) { limiter.tryAcquire(Instant.ofEpochMilli(0)) }
    var skip = true
    val q = CaptionQueue(limiter, instantWhileAbove = 4, skipSlot = { skip })
    val out = (0 until 60).flatMap { q.onEvent(CaptionQueueEvent.Final(it * 1000L, 0, "s$it")) }
    assertEquals(60, out.size)
    assertTrue(
      out.all { it.engine == CaptionEngine.Llm && !it.slotTaken && it.sentences.size == 1 }
    )
    skip = false
    val next = q.onEvent(CaptionQueueEvent.Final(61_000, 0, "x")) + q.advanceTo(70_000)
    assertTrue(next.single().slotTaken)
  }

  @Test
  fun fallbackEngineSkipsPaidModelSlotWhenSwitchOff() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online =
      ScriptedModelEngine(
        mapOf(
          free to { TranslateResult("vi:f", TranslationSource.OPENROUTER, model = free) },
          paid to { TranslateResult("vi:p", TranslationSource.OPENROUTER, model = paid) },
        )
      )
    fun engine(on: Boolean) =
      FallbackTranslateEngine(
        online,
        ScriptedOfflineEngine(),
        FakeSettingsRepository(AppSettings(models = listOf(free, paid), perMinuteLimit = on)),
        InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
        limiter,
        FakeUsageCounter(dailyCap = 1000),
        clock,
        FakeModelAvailability(),
      )
    assertEquals("vi:p", engine(false).translate("hi", Direction.EN_VI).text)
    assertEquals(listOf(paid), online.calls)
    assertEquals(TranslationSource.MLKIT, engine(true).translate("hi", Direction.EN_VI).source)
  }

  private fun fallback(
    online: ModelTranslateEngine,
    limiter: RateLimiter,
    models: List<String>,
    on: Boolean,
    usage: FakeUsageCounter = FakeUsageCounter(dailyCap = 1000),
    clk: Clock = clock,
  ) =
    FallbackTranslateEngine(
      online,
      ScriptedOfflineEngine(),
      FakeSettingsRepository(AppSettings(models = models, perMinuteLimit = on)),
      InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
      limiter,
      usage,
      clk,
      FakeModelAvailability(),
    )

  private fun ok() =
    ScriptedModelEngine(
      mapOf(
        free to { TranslateResult("vi", TranslationSource.OPENROUTER, model = free) },
        paid to { TranslateResult("vi", TranslationSource.OPENROUTER, model = paid) },
      )
    )

  @Test
  fun paidModelSwitchOffTranslatesWithFullLimiter() = runTest {
    val limiter = SlidingWindowRateLimiter(18, Duration.ofSeconds(60))
    repeat(18) { limiter.tryAcquire(clock.instant()) }
    val usage = FakeUsageCounter(dailyCap = 1000)
    val r = fallback(ok(), limiter, listOf(paid), false, usage).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.OPENROUTER, r.source)
    assertEquals(0, limiter.remaining(clock.instant()))
    assertEquals(1, usage.usage(clock.instant()).calls)
  }

  @Test
  fun freeModelSwitchOffRefusedOverLimit() = runTest {
    var now = Instant.parse("2026-01-01T10:00:00Z")
    val mutable =
      object : Clock() {
        override fun getZone() = ZoneOffset.UTC

        override fun withZone(zone: java.time.ZoneId?) = this

        override fun instant(): Instant = now
      }
    val limiter = SlidingWindowRateLimiter(18, Duration.ofSeconds(60))
    val e = fallback(ok(), limiter, listOf(free), false, clk = mutable)
    repeat(18) {
      assertEquals(TranslationSource.OPENROUTER, e.translate("hi", Direction.EN_VI).source)
    }
    assertEquals(TranslationSource.MLKIT, e.translate("hi", Direction.EN_VI).source)
    now = now.plusSeconds(61)
    assertEquals(TranslationSource.OPENROUTER, e.translate("hi", Direction.EN_VI).source)
  }

  @Test
  fun switchOnPaidModelTakesSlot() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val r = fallback(ok(), limiter, listOf(paid), true).translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
  }

  @Test
  fun dailyCapStopsPaidModelSwitchOff() = runTest {
    val online = ok()
    val r =
      fallback(online, FakeRateLimiter(), listOf(paid), false, FakeUsageCounter(dailyCap = 0))
        .translate("hi", Direction.EN_VI)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertTrue(online.calls.isEmpty())
  }
}
