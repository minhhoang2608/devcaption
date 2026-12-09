package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.UsageToday
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** In-memory counter keyed by UTC date. */
class FakeUsageCounter(var dailyCap: Int = 1000) : UsageCounter {
  private val mutex = Mutex()
  private val calls = mutableMapOf<LocalDate, Int>()

  private fun day(now: Instant): LocalDate = now.atOffset(ZoneOffset.UTC).toLocalDate()

  override suspend fun usage(now: Instant): UsageToday =
    mutex.withLock {
      val n = calls[day(now)] ?: 0
      UsageToday(n, maxOf(0, dailyCap - n))
    }

  override suspend fun record(now: Instant) {
    mutex.withLock { calls.merge(day(now), 1, Int::plus) }
  }
}
