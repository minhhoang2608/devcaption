package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The day a group of history items belongs to; the UI formats the label. */
sealed interface HistoryDay {
  data object Today : HistoryDay

  data object Yesterday : HistoryDay

  data class Date(val date: LocalDate) : HistoryDay
}

data class HistoryDayGroup(val day: HistoryDay, val items: List<HistoryItem>)

/**
 * Groups [items] by calendar day in [zone], newest day first. Item order inside a group is kept.
 */
fun groupByDay(items: List<HistoryItem>, nowMillis: Long, zone: ZoneId): List<HistoryDayGroup> {
  val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
  return items
    .groupBy { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
    .toSortedMap(compareByDescending { it })
    .map { (date, list) ->
      val day =
        when (date) {
          today -> HistoryDay.Today
          today.minusDays(1) -> HistoryDay.Yesterday
          else -> HistoryDay.Date(date)
        }
      HistoryDayGroup(day, list)
    }
}
