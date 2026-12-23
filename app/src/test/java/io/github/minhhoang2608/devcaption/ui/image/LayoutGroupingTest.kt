package io.github.minhhoang2608.devcaption.ui.image

import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.MessageInfo
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TableCell
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutGroupingTest {
  private fun line(t: String) = RecognizedLine(1, t, TextBox(0, 0, 1, 1))

  private fun msg(sender: String, side: MessageSide = MessageSide.LEFT) =
    ImageBlock(listOf(line("m")), BlockType.MESSAGE, message = MessageInfo(side, sender))

  private fun cell(table: Int, row: Int, col: Int) =
    ImageBlock(listOf(line("c")), BlockType.TABLE_CELL, cell = TableCell(table, row, col))

  @Test
  fun runsSplitOnSenderAndSideChange() {
    val items =
      groupForDisplay(
        listOf(
          msg("A"),
          msg("A"),
          msg("B"),
          msg("B", MessageSide.RIGHT),
          msg("B", MessageSide.RIGHT),
        )
      )
    val sizes = items.map { (it as DisplayItem.Run).messages.size }
    assertEquals(listOf(2, 1, 2), sizes)
    assertEquals(listOf(0, 2, 3), items.map { it.start })
  }

  @Test
  fun tableCellsAreGroupedByTable() {
    val items =
      groupForDisplay(
        listOf(cell(0, 0, 0), ImageBlock(listOf(line("p"))), cell(0, 0, 1), cell(1, 0, 0))
      )
    assertEquals(3, items.size)
    assertEquals(2, (items[0] as DisplayItem.Table).cells.size)
    assertTrue(items[1] is DisplayItem.Single)
    assertEquals(1, (items[2] as DisplayItem.Table).table)
  }

  @Test
  fun colorsFollowFirstAppearance() {
    val colors = senderColors(listOf(msg("Sarah"), msg("Tôi"), msg("Sarah"), msg("Bob")))
    assertEquals(mapOf("Sarah" to 0, "Tôi" to 1, "Bob" to 2), colors)
  }

  @Test
  fun rightSideTakesNoColorFromTheLeft() {
    val colors = senderColors(listOf(msg("Tôi", MessageSide.RIGHT), msg("Lan"), msg("Minh")))
    assertEquals(mapOf("Lan" to 0, "Minh" to 1), colors)
  }
}
