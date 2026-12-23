package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Rolling-window rate limiter. Denied calls never consume capacity. */
interface RateLimiter {
  /** Tries to take one slot at [now]. Returns true when allowed. */
  fun tryAcquire(now: Instant): Boolean

  /** Same as [tryAcquire] using the limiter's own clock. */
  fun tryAcquire(): Boolean

  /** Slots left at [now]. Read-only: never consumes a slot. */
  fun remaining(now: Instant): Int

  /** When the oldest slot frees up, or null when the whole capacity is free. Read-only. */
  fun nextRefillAt(now: Instant): Instant?

  /** Bumped on every allowed acquire, so observers can recompute [remaining]. */
  val changes: StateFlow<Long>
    get() = NO_CHANGES
}

private val NO_CHANGES: StateFlow<Long> = MutableStateFlow(0L)
