package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecentRowsTest {
  private fun row(id: Long, source: String, direction: Direction = Direction.EN_VI) =
    HistoryItem(
      id = id,
      source = source,
      result = "r$id",
      direction = direction,
      engine = "e",
      createdAt = id,
    )

  @Test
  fun duplicatesShowOnceKeepingNewest() {
    val rows =
      recentRows(
        listOf(
          row(4, "Deploy failed"),
          row(3, "Deploy failed"),
          row(2, "Lỗi build", Direction.VI_EN),
          row(1, "Rollback the release"),
        )
      )
    assertEquals(listOf(4L, 2L, 1L), rows.map { it.id })
  }

  @Test
  fun sameTextInOtherDirectionStaysSeparate() {
    val rows = recentRows(listOf(row(2, "Deploy failed", Direction.VI_EN), row(1, "Deploy failed")))
    assertEquals(listOf(2L, 1L), rows.map { it.id })
  }

  @Test
  fun limitsToThreeNewestDistinct() {
    assertEquals(
      listOf(5L, 4L, 3L),
      recentRows((5L downTo 1L).map { row(it, "s$it") }).map { it.id },
    )
  }

  @Test
  fun emptyAndAllDuplicates() {
    assertTrue(recentRows(emptyList()).isEmpty())
    assertEquals(listOf(3L), recentRows((3L downTo 1L).map { row(it, "same") }).map { it.id })
  }
}
