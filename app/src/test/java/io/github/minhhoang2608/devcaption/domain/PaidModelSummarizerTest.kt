package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** #716: with the per-minute switch off, a paid summary model takes no slot and does not wait. */
class PaidModelSummarizerTest {
  private val reply = "## Tóm tắt\n- Nhóm đã xem lại kế hoạch triển khai."
  private val paid = "vendor/paid"

  private fun rig(
    limiter: FakeRateLimiter,
    models: List<String>,
    on: Boolean,
    usage: FakeUsageCounter = FakeUsageCounter(dailyCap = 1000),
    engine: RecordingEngine = RecordingEngine { _, _ -> reply },
  ) =
    SummarizerRig(
      engine,
      models = models,
      rateLimiter = limiter,
      usage = usage,
      perMinuteLimit = on,
      maxWaitMs = 5_000,
    )

  private val turns = arrayOf(0 to "We reviewed the deployment plan", 1 to "Agreed, ship it")

  @Test
  fun paidModelSwitchOffSummarisesWithFullLimiter() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val r = rig(limiter, listOf(paid), false)
    val result = r.summarizer.summarize(r.detail(*turns))
    assertTrue(result is SummarizeResult.Success)
    assertEquals(0L, currentTime)
    assertEquals(0, limiter.attempts)
  }

  @Test
  fun paidModelSwitchOffIgnoresCaptionReserve() = runTest {
    val limiter = FakeRateLimiter()
    repeat(12) { limiter.tryAcquire() } // 6 left == reserve
    val before = limiter.attempts
    val r = rig(limiter, listOf(paid), false)
    assertTrue(r.summarizer.summarize(r.detail(*turns)) is SummarizeResult.Success)
    assertEquals(0L, currentTime)
    assertEquals(before, limiter.attempts)
  }

  @Test
  fun freeModelSwitchOffWaitsThenNoCallsLeft() = runTest {
    val limiter = FakeRateLimiter()
    repeat(18) { limiter.tryAcquire() }
    val engine = RecordingEngine { _, _ -> reply }
    val r = rig(limiter, listOf("v/f:free"), false, engine = engine)
    val result = r.summarizer.summarize(r.detail(*turns))
    assertEquals(SummarizeResult.Failure(SummaryFailure.NO_CALLS_LEFT), result)
    assertEquals(5_000L, currentTime)
    assertTrue(engine.calls.isEmpty())
  }

  @Test
  fun switchOnPaidModelFullLimiterNoCallsLeft() = runTest {
    val limiter = FakeRateLimiter()
    repeat(18) { limiter.tryAcquire() }
    val r = rig(limiter, listOf(paid), true)
    assertEquals(
      SummarizeResult.Failure(SummaryFailure.NO_CALLS_LEFT),
      r.summarizer.summarize(r.detail(*turns)),
    )
  }

  @Test
  fun dailyCapStopsPaidModelSummary() = runTest {
    val engine = RecordingEngine { _, _ -> reply }
    val r = rig(FakeRateLimiter(), listOf(paid), false, FakeUsageCounter(dailyCap = 0), engine)
    assertEquals(
      SummarizeResult.Failure(SummaryFailure.NO_CALLS_LEFT),
      r.summarizer.summarize(r.detail(*turns)),
    )
    assertTrue(engine.calls.isEmpty())
  }
}
