package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Allows at most [limit] calls in any window `(t - window, t]`. Only allowed calls are recorded. A
 * `now` that goes backwards is tolerated (older entries are simply kept). Wall-clock jumps may
 * mis-evict; a caller may pass a monotonic [Clock] later.
 */
class SlidingWindowRateLimiter(
  private val limit: Int = 18,
  window: Duration = Duration.ofSeconds(60),
  private val clock: Clock = Clock.systemUTC(),
) : RateLimiter {
  private val windowMs = window.toMillis()
  private val allowed = ArrayDeque<Long>()

  init {
    require(limit > 0) { "limit must be > 0" }
    require(windowMs > 0) { "window must be > 0" }
  }

  @Synchronized
  override fun tryAcquire(now: Instant): Boolean {
    val t = now.toEpochMilli()
    while (allowed.isNotEmpty() && allowed.first() <= t - windowMs) allowed.removeFirst()
    if (allowed.size >= limit) return false
    allowed.addLast(t)
    return true
  }

  override fun tryAcquire(): Boolean = tryAcquire(clock.instant())
}
