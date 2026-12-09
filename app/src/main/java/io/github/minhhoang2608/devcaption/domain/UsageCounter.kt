package io.github.minhhoang2608.devcaption.domain

import java.time.Instant

data class UsageToday(val calls: Int, val remaining: Int)

/**
 * Counts translation calls per UTC day. The daily cap comes from settings (`dailyCap`, default
 * 1000).
 */
interface UsageCounter {
  suspend fun usage(now: Instant): UsageToday

  suspend fun record(now: Instant)
}
