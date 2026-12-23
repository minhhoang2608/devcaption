package io.github.minhhoang2608.devcaption.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HistoryGroupingTest {
  private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

  private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) =
    ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

  private fun item(createdAt: Long, id: Long = createdAt) =
    HistoryItem(
      id = id,
      source = "s",
      result = "r",
      direction = Direction.EN_VI,
      engine = "x",
      createdAt = createdAt,
    )

  private val now = at(2026, 12, 20, 12, 0)

  @Test
  fun todayYesterdayAndDate() {
    val items = listOf(item(now), item(now - 86_400_000), item(now - 3 * 86_400_000))
    val groups = groupByDay(items, now, zone)
    assertEquals(
      listOf(HistoryDay.Today, HistoryDay.Yesterday, HistoryDay.Date(LocalDate.of(2026, 12, 17))),
      groups.map { it.day },
    )
  }

  @Test
  fun midnightBoundaryInZone() {
    val groups =
      groupByDay(listOf(item(at(2026, 12, 20, 0, 1)), item(at(2026, 12, 19, 23, 59))), now, zone)
    assertEquals(listOf(HistoryDay.Today, HistoryDay.Yesterday), groups.map { it.day })
  }

  @Test
  fun sameOlderDateSharesGroupAndOrderKept() {
    val a = item(at(2026, 12, 10, 18, 0), 2)
    val b = item(at(2026, 12, 10, 8, 0), 1)
    val groups = groupByDay(listOf(a, b), now, zone)
    assertEquals(1, groups.size)
    assertEquals(listOf(a, b), groups[0].items)
  }

  @Test
  fun emptyInput() {
    assertTrue(groupByDay(emptyList(), now, zone).isEmpty())
  }
}
