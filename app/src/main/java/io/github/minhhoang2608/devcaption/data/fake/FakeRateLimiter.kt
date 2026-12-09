package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.RateLimiter
import java.time.Instant

/** Test/E2E limiter: allows or denies everything depending on [allow]; counts [attempts]. */
class FakeRateLimiter(@Volatile var allow: Boolean = true) : RateLimiter {
  @Volatile
  var attempts: Int = 0
    private set

  override fun tryAcquire(now: Instant): Boolean = tryAcquire()

  @Synchronized
  override fun tryAcquire(): Boolean {
    attempts++
    return allow
  }
}
