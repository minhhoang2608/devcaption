package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.DailyUsage
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.domain.remainingCalls
import io.github.minhhoang2608.devcaption.domain.utcDate
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** In-memory counter keyed by UTC date. */
class FakeUsageCounter(var dailyCap: Int = 1000) : UsageCounter {
  private data class Counts(
    val llm: Int = 0,
    val offline: Int = 0,
    val deepgramSeconds: Int = 0,
    val sonioxSeconds: Int = 0,
  )

  private val mutex = Mutex()
  private val counts = mutableMapOf<LocalDate, Counts>()

  private fun day(now: Instant): LocalDate = LocalDate.parse(utcDate(now))

  override suspend fun usage(now: Instant): UsageToday =
    mutex.withLock {
      val n = counts[day(now)]?.llm ?: 0
      UsageToday(n, remainingCalls(dailyCap, n))
    }

  override suspend fun record(now: Instant) {
    update(now) { it.copy(llm = it.llm + 1) }
  }

  override suspend fun recordOffline(now: Instant) {
    update(now) { it.copy(offline = it.offline + 1) }
  }

  override suspend fun recordDeepgramSeconds(now: Instant, seconds: Int) {
    require(seconds >= 0) { "seconds must be >= 0" }
    update(now) { it.copy(deepgramSeconds = it.deepgramSeconds + seconds) }
  }

  override suspend fun recordSonioxSeconds(now: Instant, seconds: Int) {
    require(seconds >= 0) { "seconds must be >= 0" }
    update(now) { it.copy(sonioxSeconds = it.sonioxSeconds + seconds) }
  }

  override suspend fun lastDays(now: Instant, days: Int): List<DailyUsage> {
    require(days >= 1) { "days must be >= 1" }
    return mutex.withLock {
      val end = day(now)
      (days - 1 downTo 0).map { back ->
        val d = end.minusDays(back.toLong())
        val c = counts[d] ?: Counts()
        DailyUsage(d.toString(), c.llm, c.offline, c.deepgramSeconds, c.sonioxSeconds)
      }
    }
  }

  private suspend fun update(now: Instant, f: (Counts) -> Counts) {
    mutex.withLock {
      val d = day(now)
      counts[d] = f(counts[d] ?: Counts())
    }
  }
}
