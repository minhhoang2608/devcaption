package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WeeklyUsageTest {
  private val now = Instant.parse("2026-12-23T00:30:00Z")

  private fun daysAgo(n: Long) = now.minus(n, ChronoUnit.DAYS)

  @Test
  fun sevenDaysTodayLastWithTheCountersTotals() = runTest {
    val counter = FakeUsageCounter(dailyCap = 10)
    repeat(3) { counter.record(now) }
    counter.recordOffline(now)
    counter.recordDeepgramSeconds(now, 90)
    repeat(5) { counter.record(daysAgo(6)) }
    repeat(2) { counter.recordOffline(daysAgo(2)) }
    counter.recordDeepgramSeconds(daysAgo(2), 600)
    counter.recordSonioxSeconds(daysAgo(1), 30)
    repeat(9) { counter.record(daysAgo(7)) } // outside the week

    val week = counter.week(now)

    assertEquals(
      listOf(
        "2026-12-17",
        "2026-12-18",
        "2026-12-19",
        "2026-12-20",
        "2026-12-21",
        "2026-12-22",
        "2026-12-23",
      ),
      week.days.map { it.date },
    )
    assertEquals(counter.lastDays(now), week.days)
    assertEquals("2026-12-23", week.today.date)
    assertEquals(3, week.today.llmCalls)
    assertEquals(8, week.llmCalls)
    assertEquals(3, week.offlineCalls)
    assertEquals(11.5, week.deepgramMinutes)
    assertEquals(0.5, week.sonioxMinutes)
    assertEquals(counter.usage(now).remaining, week.remainingToday)
    assertEquals(7, week.remainingToday)
  }

  @Test
  fun unusedWeekIsZeroFilled() = runTest {
    val week = FakeUsageCounter(dailyCap = 10).week(now)
    assertEquals(7, week.days.size)
    assertEquals(0, week.llmCalls)
    assertEquals(10, week.remainingToday)
  }
}
