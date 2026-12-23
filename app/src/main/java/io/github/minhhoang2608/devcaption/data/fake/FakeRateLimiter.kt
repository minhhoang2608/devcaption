package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.RateLimiter
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Test/E2E limiter: allows or denies everything depending on [allow]; counts [attempts]. It also
 * tracks a [callsLeft] counter (starts at [capacity]) that drops on each allowed call until
 * [refill].
 */
class FakeRateLimiter(@Volatile var allow: Boolean = true, private val capacity: Int = 18) :
  RateLimiter {
  @Volatile
  var attempts: Int = 0
    private set

  private val _changes = MutableStateFlow(0L)
  override val changes: StateFlow<Long> = _changes

  private val left = MutableStateFlow(capacity)
  val callsLeft: StateFlow<Int> = left

  override fun tryAcquire(now: Instant): Boolean = tryAcquire()

  @Synchronized
  override fun tryAcquire(): Boolean {
    attempts++
    if (allow && left.value > 0) left.value--
    if (allow) _changes.value++
    return allow
  }

  override fun remaining(now: Instant): Int = left.value

  /** The fake never refills by itself; call [refill]. */
  override fun nextRefillAt(now: Instant): Instant? = null

  fun refill() {
    left.value = capacity
    _changes.value++
  }
}
