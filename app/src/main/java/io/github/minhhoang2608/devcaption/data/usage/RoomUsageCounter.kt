package io.github.minhhoang2608.devcaption.data.usage

import io.github.minhhoang2608.devcaption.data.db.UsageDayDao
import io.github.minhhoang2608.devcaption.domain.DailyUsage
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.domain.remainingCalls
import io.github.minhhoang2608.devcaption.domain.utcDate
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first

/** Room-backed [UsageCounter]. Days are UTC dates; the cap is read live from settings. */
class RoomUsageCounter(private val dao: UsageDayDao, private val settings: SettingsRepository) :
  UsageCounter {

  override suspend fun usage(now: Instant): UsageToday {
    val calls = dao.get(utcDate(now))?.openRouterCalls ?: 0
    return UsageToday(calls, remainingCalls(settings.settings.first().dailyCap, calls))
  }

  override suspend fun record(now: Instant) = dao.addOpenRouterCall(utcDate(now))

  override suspend fun recordOffline(now: Instant) = dao.addOfflineCall(utcDate(now))

  override suspend fun recordDeepgramSeconds(now: Instant, seconds: Int) {
    require(seconds >= 0) { "seconds must be >= 0" }
    dao.addDeepgramSeconds(utcDate(now), seconds.toLong())
  }

  override suspend fun recordSonioxSeconds(now: Instant, seconds: Int) {
    require(seconds >= 0) { "seconds must be >= 0" }
    dao.addSonioxSeconds(utcDate(now), seconds.toLong())
  }

  override suspend fun lastDays(now: Instant, days: Int): List<DailyUsage> {
    require(days >= 1) { "days must be >= 1" }
    val end = now.atOffset(ZoneOffset.UTC).toLocalDate()
    val start = end.minusDays((days - 1).toLong())
    val byDate = dao.range(start.toString(), end.toString()).associateBy { it.date }
    return (0 until days).map { i ->
      val d = start.plusDays(i.toLong()).toString()
      val e = byDate[d]
      DailyUsage(
        d,
        e?.openRouterCalls ?: 0,
        e?.offlineCalls ?: 0,
        (e?.deepgramSeconds ?: 0L).toInt(),
        (e?.sonioxSeconds ?: 0L).toInt(),
      )
    }
  }
}
