package io.github.minhhoang2608.devcaption.domain

import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

/**
 * Calls left in the current rate-limit window. Recomputed when a call is recorded and when the
 * oldest slot expires; no ticker runs while the window is empty.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun llmCallsLeft(limiter: RateLimiter, clock: Clock): Flow<Int> =
  limiter.changes
    .flatMapLatest {
      flow {
        val now = clock.instant()
        emit(limiter.remaining(now))
        val next = limiter.nextRefillAt(now)
        if (next != null) {
          delay(Duration.between(now, next).toMillis().coerceAtLeast(1))
          emit(limiter.remaining(clock.instant()))
          // Further expiries: loop through the remaining slots.
          while (true) {
            val n = clock.instant()
            val following = limiter.nextRefillAt(n) ?: break
            delay(Duration.between(n, following).toMillis().coerceAtLeast(1))
            emit(limiter.remaining(clock.instant()))
          }
        }
      }
    }
    .distinctUntilChanged()
