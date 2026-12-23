package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SlidingWindowRateLimiterTest {
  private fun at(ms: Long) = Instant.ofEpochMilli(ms)

  private fun full(l: SlidingWindowRateLimiter) {
    for (i in 0..17) assertTrue(l.tryAcquire(at(i * 1000L)))
  }

  @Test
  fun eighteenAllowedNineteenthDenied() {
    val l = SlidingWindowRateLimiter()
    full(l)
    assertFalse(l.tryAcquire(at(17_500)))
  }

  @Test
  fun oldestLeavingWindowFreesOneSlot() {
    val l = SlidingWindowRateLimiter()
    full(l)
    assertFalse(l.tryAcquire(at(59_999)))
    assertTrue(l.tryAcquire(at(60_000)))
    assertFalse(l.tryAcquire(at(60_001)))
    assertFalse(l.tryAcquire(at(60_999)))
    assertTrue(l.tryAcquire(at(61_000)))
  }

  @Test
  fun deniedRequestsDoNotConsumeCapacity() {
    val l = SlidingWindowRateLimiter()
    for (i in 1..18) assertTrue(l.tryAcquire(at(0)))
    for (ms in 100L..59_999L step 500L) assertFalse(l.tryAcquire(at(ms)))
    assertTrue(l.tryAcquire(at(60_000)))
  }

  private class MutableClock(var now: Instant) : Clock() {
    override fun getZone() = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId?) = this

    override fun instant(): Instant = now
  }

  @Test
  fun noArgOverloadUsesClock() {
    val clock = MutableClock(at(0))
    val l = SlidingWindowRateLimiter(2, Duration.ofSeconds(10), clock)
    assertTrue(l.tryAcquire())
    assertTrue(l.tryAcquire())
    assertFalse(l.tryAcquire())
    clock.now = at(10_000)
    assertTrue(l.tryAcquire())
  }

  @Test
  fun customLimitAndWindow() {
    val l = SlidingWindowRateLimiter(1, Duration.ofMillis(100))
    assertTrue(l.tryAcquire(at(0)))
    assertFalse(l.tryAcquire(at(99)))
    assertTrue(l.tryAcquire(at(100)))
  }

  @Test
  fun invalidArgumentsRejected() {
    assertThrows(IllegalArgumentException::class.java) { SlidingWindowRateLimiter(0) }
    assertThrows(IllegalArgumentException::class.java) {
      SlidingWindowRateLimiter(1, Duration.ZERO)
    }
    assertEquals(true, SlidingWindowRateLimiter(1).tryAcquire(at(0)))
  }
}

class SlidingWindowRateLimiterRemainingTest {
  @org.junit.Test
  fun remaining_and_nextRefillAt_neverConsume() {
    val l = SlidingWindowRateLimiter(2, java.time.Duration.ofSeconds(10))
    val t0 = java.time.Instant.parse("2026-01-01T00:00:00Z")
    org.junit.Assert.assertEquals(2, l.remaining(t0))
    org.junit.Assert.assertNull(l.nextRefillAt(t0))
    l.tryAcquire(t0)
    repeat(3) { org.junit.Assert.assertEquals(1, l.remaining(t0)) }
    org.junit.Assert.assertEquals(t0.plusSeconds(10), l.nextRefillAt(t0))
    org.junit.Assert.assertEquals(2, l.remaining(t0.plusSeconds(10)))
  }
}
