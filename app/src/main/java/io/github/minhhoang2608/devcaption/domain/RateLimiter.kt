package io.github.minhhoang2608.devcaption.domain

import java.time.Instant

/** Rolling-window rate limiter. Denied calls never consume capacity. */
interface RateLimiter {
  /** Tries to take one slot at [now]. Returns true when allowed. */
  fun tryAcquire(now: Instant): Boolean

  /** Same as [tryAcquire] using the limiter's own clock. */
  fun tryAcquire(): Boolean
}
