package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentLatencyLogTest {
  private val clock = Clock.fixed(Instant.parse("2026-12-12T03:04:05Z"), ZoneOffset.UTC)

  private fun entry(card: Long) =
    LatencyEntry(
      cardId = card,
      send = 1,
      waitMs = 1834,
      firstMs = 2410,
      source = CaptionSource.Online,
      model = "m:free",
      reason = null,
      inflight = 0,
      sendsLastMin = 3,
    )

  @Test
  fun keepsOnlyTheNewestLines_oldestFirst() {
    val log = RecentLatencyLog(capacity = 3, clock = clock, zone = ZoneOffset.UTC)
    (1L..5L).forEach { log.reply(entry(it)) }
    val lines = log.lines()
    assertEquals(3, lines.size)
    assertTrue(lines[0].contains("card=3 "))
    assertTrue(lines[2].contains("card=5 "))
  }

  @Test
  fun lineIsLocalTimeThenTheLogcatLine() {
    val log = RecentLatencyLog(clock = clock, zone = ZoneId.of("Asia/Ho_Chi_Minh"))
    log.reply(entry(7))
    assertEquals("10:04:05 ${entry(7).line()}", log.lines().single())
  }

  @Test
  fun passesEveryEntryOn() {
    val passed = mutableListOf<LatencyEntry>()
    val log = RecentLatencyLog(capacity = 1, next = { passed += it }, clock = clock)
    log.reply(entry(1))
    log.reply(entry(2))
    assertEquals(listOf(entry(1), entry(2)), passed)
  }

  @Test
  fun failedAttemptIsLoggedAndPassedOn() {
    val passed = mutableListOf<FailedAttempt>()
    val next =
      object : LatencyLog {
        override fun reply(entry: LatencyEntry) = Unit

        override fun attemptFailed(attempt: FailedAttempt) {
          passed += attempt
        }
      }
    val log = RecentLatencyLog(next = next, clock = clock, zone = ZoneOffset.UTC)
    val a = FailedAttempt("m", 429, FailureReason.RateLimited)
    log.attemptFailed(a)
    assertEquals("03:04:05 failed model=m status=429 reason=rate_limited", log.lines().single())
    assertEquals(listOf(a), passed)
  }

  @Test
  fun keepsFiftyByDefault() {
    val log = RecentLatencyLog(clock = clock)
    (1L..60L).forEach { log.reply(entry(it)) }
    assertEquals(50, log.lines().size)
    assertTrue(log.lines().first().contains("card=11 "))
  }

  @Test
  fun modelNotFoundLineIsFormatted() {
    val log = RecentLatencyLog(clock = clock, zone = ZoneOffset.UTC)
    log.layoutFailed(
      io.github.minhhoang2608.devcaption.domain.image.LayoutAttempt(
        "a/b:free",
        io.github.minhhoang2608.devcaption.domain.image.LayoutFailure.MODEL_NOT_FOUND,
        404,
      )
    )
    assertEquals(
      listOf("03:04:05 layout_failed model=a/b:free reason=MODEL_NOT_FOUND http=404"),
      log.lines(),
    )
  }

  @Test
  fun layoutFailureLineHasModelAndStatusOnly() {
    val log = RecentLatencyLog(clock = clock, zone = ZoneOffset.UTC)
    log.layoutFailed(
      io.github.minhhoang2608.devcaption.domain.image.LayoutAttempt(
        "google/x:free",
        io.github.minhhoang2608.devcaption.domain.image.LayoutFailure.RATE_LIMITED,
        429,
      )
    )
    assertEquals(
      listOf("03:04:05 layout_failed model=google/x:free reason=RATE_LIMITED http=429"),
      log.lines(),
    )
  }
}
