package io.github.minhhoang2608.devcaption.domain

import java.time.Instant

/** Usage of the last 7 UTC days, oldest first, so [today] is the last entry. */
data class WeeklyUsage(val days: List<DailyUsage>, val remainingToday: Int) {
  val today: DailyUsage
    get() = days.last()

  val llmCalls: Int
    get() = days.sumOf { it.llmCalls }

  val offlineCalls: Int
    get() = days.sumOf { it.offlineCalls }

  val deepgramMinutes: Double
    get() = days.sumOf { it.deepgramSeconds } / 60.0

  val sonioxMinutes: Double
    get() = days.sumOf { it.sonioxSeconds } / 60.0
}

const val WEEK_DAYS = 7

/** The week ending at the UTC day of [now], straight from the counter's own numbers. */
suspend fun UsageCounter.week(now: Instant): WeeklyUsage =
  WeeklyUsage(lastDays(now, WEEK_DAYS), usage(now).remaining)
