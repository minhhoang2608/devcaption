package io.github.minhhoang2608.devcaption.data.fake

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeRateLimiterTest {
  @Test
  fun togglesAndCountsAttempts() {
    val f = FakeRateLimiter()
    assertTrue(f.tryAcquire())
    f.allow = false
    assertFalse(f.tryAcquire(Instant.EPOCH))
    assertEquals(2, f.attempts)
  }
}
