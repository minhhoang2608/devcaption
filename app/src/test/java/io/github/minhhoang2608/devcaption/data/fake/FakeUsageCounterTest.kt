package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.UsageToday
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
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

  @Test
  fun lastDaysCountsLlmPerUtcDay() = runTest {
    val c = FakeUsageCounter()
    repeat(3) { c.record(Instant.parse("2025-03-01T23:30:00Z")) }
    repeat(2) { c.record(Instant.parse("2025-03-02T00:30:00Z")) }
    val days = c.lastDays(Instant.parse("2025-03-02T00:30:00Z")).takeLast(2)
    assertEquals(listOf("2025-03-01", "2025-03-02"), days.map { it.date })
    assertEquals(listOf(3, 2), days.map { it.llmCalls })
  }

  @Test
  fun recordOfflineLeavesLlmUnchanged() = runTest {
    val c = FakeUsageCounter()
    c.record(noon)
    repeat(2) { c.recordOffline(noon) }
    val today = c.lastDays(noon).last()
    assertEquals(2, today.offlineCalls)
    assertEquals(1, today.llmCalls)
    assertEquals(1, c.usage(noon).calls)
  }

  @Test
  fun deepgramSecondsAndMinutes() = runTest {
    val c = FakeUsageCounter()
    c.recordDeepgramSeconds(noon, 90)
    assertEquals(90, c.lastDays(noon).last().deepgramSeconds)
    assertEquals(1.5, c.lastDays(noon).last().deepgramMinutes)
    c.recordDeepgramSeconds(noon, 30)
    assertEquals(120, c.lastDays(noon).last().deepgramSeconds)
    assertEquals(2.0, c.lastDays(noon).last().deepgramMinutes)
  }

  @Test
  fun sonioxSecondsAddUpAndLeaveOthersUntouched() = runTest {
    val c = FakeUsageCounter()
    c.recordSonioxSeconds(noon, 40)
    c.recordSonioxSeconds(noon, 50)
    val d = c.lastDays(noon).last()
    assertEquals(90, d.sonioxSeconds)
    assertEquals(1.5, d.sonioxMinutes)
    assertEquals(0, d.llmCalls + d.offlineCalls + d.deepgramSeconds)
    assertEquals(UsageToday(0, 1000), c.usage(noon))
    assertThrows(IllegalArgumentException::class.java) {
      kotlinx.coroutines.runBlocking { c.recordSonioxSeconds(noon, -1) }
    }
  }

  @Test
  fun sonioxSplitsAtUtcMidnight() = runTest {
    val c = FakeUsageCounter()
    c.recordSonioxSeconds(Instant.parse("2026-12-09T23:59:59Z"), 10)
    c.recordSonioxSeconds(Instant.parse("2026-12-10T00:00:01Z"), 20)
    val days = c.lastDays(Instant.parse("2026-12-10T12:00:00Z"), 2)
    assertEquals(listOf("2026-12-09", "2026-12-10"), days.map { it.date })
    assertEquals(listOf(10, 20), days.map { it.sonioxSeconds })
  }

  @Test
  fun lastDaysReportsSonioxPerDayZeroFilled() = runTest {
    val c = FakeUsageCounter()
    c.recordSonioxSeconds(noon.minusSeconds(6 * 86_400), 60)
    c.recordSonioxSeconds(noon, 30)
    val days = c.lastDays(noon)
    assertEquals(7, days.size)
    assertEquals(listOf(60, 0, 0, 0, 0, 0, 30), days.map { it.sonioxSeconds })
  }

  @Test
  fun emptyLastDaysIsSevenZeroDays() = runTest {
    val days = FakeUsageCounter().lastDays(Instant.parse("2025-03-02T00:30:00Z"))
    assertEquals(
      listOf(
        "2025-02-24",
        "2025-02-25",
        "2025-02-26",
        "2025-02-27",
        "2025-02-28",
        "2025-03-01",
        "2025-03-02",
      ),
      days.map { it.date },
    )
    assertTrue(days.all { it.llmCalls == 0 && it.offlineCalls == 0 && it.deepgramSeconds == 0 })
  }

  @Test
  fun lastDaysCustomLengthAndOrder() = runTest {
    val c = FakeUsageCounter()
    c.record(Instant.parse("2025-02-27T10:00:00Z"))
    c.record(Instant.parse("2025-03-01T10:00:00Z"))
    val days = c.lastDays(Instant.parse("2025-03-02T10:00:00Z"), 3)
    assertEquals(listOf("2025-02-28", "2025-03-01", "2025-03-02"), days.map { it.date })
    assertEquals(listOf(0, 1, 0), days.map { it.llmCalls })
  }

  @Test
  fun vietnamMorningBeforeSevenIsPreviousUtcDay() = runTest {
    val c = FakeUsageCounter()
    c.record(Instant.parse("2025-03-02T06:59:59+07:00"))
    val days = c.lastDays(Instant.parse("2025-03-02T12:00:00Z"), 2)
    assertEquals(listOf(1, 0), days.map { it.llmCalls })
  }
}
