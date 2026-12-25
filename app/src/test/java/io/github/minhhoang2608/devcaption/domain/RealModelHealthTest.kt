package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RealModelHealthTest {
  private class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = now
  }

  private val start = Instant.parse("2026-01-01T10:00:00Z")
  private val clock = MutableClock(start)
  private val health = RealModelHealth(clock)

  private fun fail(status: Int?, times: Int = 1, timeout: Boolean = false) =
    repeat(times) { health.recordFailure("a", status, timeout) }

  @Test
  fun threeConsecutive4xxSkipForTenMinutes() {
    fail(400)
    fail(403)
    assertFalse(health.isSkipped("a"))
    fail(402)
    assertTrue(health.isSkipped("a"))
    assertEquals(start.plus(Duration.ofMinutes(10)), health.states.value["a"]?.skippedUntil)
    assertFalse(health.isSkipped("b"))
  }

  @Test
  fun twoFailuresDoNotSkip() {
    fail(403, 2)
    assertFalse(health.isSkipped("a"))
  }

  @Test
  fun `401 and 408 do not count`() {
    fail(401, 3)
    fail(408, 3)
    assertFalse(health.isSkipped("a"))
  }

  @Test
  fun skipEndsAfterTenMinutes() {
    fail(403, 3)
    clock.now = start.plusSeconds(599)
    assertTrue(health.isSkipped("a"))
    clock.now = start.plusSeconds(600)
    assertFalse(health.isSkipped("a"))
  }

  @Test
  fun successResetsCounters() {
    fail(403, 2)
    health.recordSuccess("a")
    fail(403, 2)
    assertFalse(health.isSkipped("a"))
    assertEquals(2, health.states.value["a"]?.consecutive4xx)
  }

  @Test
  fun fourxxAfterExpiryReskips() {
    fail(403, 3)
    clock.now = start.plusSeconds(601)
    fail(403)
    assertTrue(health.isSkipped("a"))
    assertEquals(clock.now.plus(Duration.ofMinutes(10)), health.states.value["a"]?.skippedUntil)
  }

  @Test
  fun successAfterExpiryClearsSkip() {
    fail(403, 3)
    clock.now = start.plusSeconds(601)
    health.recordSuccess("a")
    fail(403, 2)
    assertFalse(health.isSkipped("a"))
    assertNull(health.states.value["a"]?.skippedUntil)
  }

  @Test
  fun serverErrorsAndTimeoutsDoNotCount() {
    fail(500, 3)
    fail(null, 3, timeout = true)
    assertFalse(health.isSkipped("a"))
    fail(403)
    fail(403)
    fail(500)
    fail(403)
    assertFalse(health.isSkipped("a"))
    assertEquals(10, health.states.value["a"]?.consecutiveFailures)
  }
}
