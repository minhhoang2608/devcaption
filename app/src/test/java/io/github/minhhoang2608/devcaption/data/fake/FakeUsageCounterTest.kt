package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.UsageToday
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeUsageCounterTest {
  private val noon = Instant.parse("2026-01-05T12:00:00Z")

  @Test
  fun threeCalls() = runTest {
    val c = FakeUsageCounter()
    repeat(3) { c.record(noon) }
    assertEquals(UsageToday(3, 997), c.usage(noon))
  }

  @Test
  fun freshDay() = runTest { assertEquals(UsageToday(0, 1000), FakeUsageCounter().usage(noon)) }

  @Test
  fun capReached() = runTest {
    val c = FakeUsageCounter(dailyCap = 2)
    repeat(3) { c.record(noon) }
    assertEquals(UsageToday(3, 0), c.usage(noon))
  }

  @Test
  fun utcDayBoundary() = runTest {
    val c = FakeUsageCounter()
    c.record(Instant.parse("2026-01-05T23:59:59Z"))
    assertEquals(0, c.usage(Instant.parse("2026-01-06T00:00:00Z")).calls)
    assertEquals(1, c.usage(Instant.parse("2026-01-05T23:59:59Z")).calls)
  }
}
