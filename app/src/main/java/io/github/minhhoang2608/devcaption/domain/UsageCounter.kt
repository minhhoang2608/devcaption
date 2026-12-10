package io.github.minhhoang2608.devcaption.domain

import java.time.Instant

data class UsageToday(val calls: Int, val remaining: Int)

/** Usage of one UTC day. [date] is the UTC date as `yyyy-MM-dd`. */
data class DailyUsage(
  val date: String,
  val llmCalls: Int,
  val offlineCalls: Int,
  val deepgramSeconds: Int,
  val sonioxSeconds: Int = 0,
) {
  val sonioxMinutes: Double
    get() = sonioxSeconds / 60.0

  val deepgramMinutes: Double
    get() = deepgramSeconds / 60.0
}

/**
 * Counts translation calls per UTC day. The daily cap comes from settings (`dailyCap`, default
 * 1000).
 */
interface UsageCounter {
  suspend fun usage(now: Instant): UsageToday

  /** Records one LLM (OpenRouter) call. */
  suspend fun record(now: Instant)

  /** Records one offline (ML Kit) translation. Does not change the LLM count. */
  suspend fun recordOffline(now: Instant)

  /** Adds [seconds] (>= 0) of Deepgram speech time to the UTC day of [now]. */
  suspend fun recordDeepgramSeconds(now: Instant, seconds: Int)

  /** Adds [seconds] (>= 0) of Soniox speech time to the UTC day of [now]. */
  suspend fun recordSonioxSeconds(now: Instant, seconds: Int)

  /**
   * Usage per UTC day, oldest to newest. Always [days] entries ending at the UTC day of [now],
   * zero-filled for days without data.
   */
  suspend fun lastDays(now: Instant, days: Int = 7): List<DailyUsage>
}
