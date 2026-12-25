package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VisionModelCooldownTest {
  private class MutableClock(var now: Instant) : Clock() {
    override fun getZone() = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId?) = this

    override fun instant(): Instant = now
  }

  private val clock = MutableClock(Instant.parse("2026-01-01T10:00:00Z"))
  private val cooldown = VisionModelCooldown(clock)

  @Test
  fun untouchedListKeepsItsOrder() {
    assertEquals(listOf("a", "b", "c"), cooldown.order(listOf("a", "b", "c")))
  }

  @Test
  fun demotedModelGoesLastAndOthersKeepOrder() {
    cooldown.demote("a")
    assertEquals(listOf("b", "c", "a"), cooldown.order(listOf("a", "b", "c")))
    cooldown.demote("b")
    assertEquals(listOf("c", "a", "b"), cooldown.order(listOf("a", "b", "c")))
  }

  @Test
  fun demotionEndsAfterFiveMinutes() {
    cooldown.demote("a")
    clock.now = clock.now.plus(Duration.ofMinutes(5).minusSeconds(1))
    assertEquals(listOf("b", "a"), cooldown.order(listOf("a", "b")))
    clock.now = clock.now.plusSeconds(1)
    assertEquals(listOf("a", "b"), cooldown.order(listOf("a", "b")))
  }
}
