package io.github.minhhoang2608.devcaption.ui.image

import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.MessageSide

/** What the layout view draws, in reading order. */
sealed interface DisplayItem {
  /** First block index of the item, used for test tags. */
  val start: Int

  data class Single(val block: ImageBlock, override val start: Int) : DisplayItem

  /** Consecutive messages from the same sender on the same side. */
  data class Run(val messages: List<ImageBlock>, override val start: Int) : DisplayItem

  /** All cells of one table. */
  data class Table(val table: Int, val cells: List<ImageBlock>, override val start: Int) :
    DisplayItem
}

/** Groups blocks into runs and tables; every other block stays single. Order is kept. */
fun groupForDisplay(blocks: List<ImageBlock>): List<DisplayItem> {
  val items = ArrayList<DisplayItem>()
  val tables = HashMap<Int, MutableList<ImageBlock>>()
  var i = 0
  while (i < blocks.size) {
    val block = blocks[i]
    val info = block.message
    val cell = block.cell
    if (block.type == BlockType.MESSAGE && info != null) {
      val run = arrayListOf(block)
      var j = i + 1
      while (j < blocks.size) {
        val next = blocks[j]
        val nextInfo = next.message
        if (
          next.type == BlockType.MESSAGE &&
            nextInfo != null &&
            nextInfo.sender == info.sender &&
            nextInfo.side == info.side
        ) {
          run += next
          j++
        } else break
      }
      items += DisplayItem.Run(run, i)
      i = j
      continue
    }
    if (block.type == BlockType.TABLE_CELL && cell != null) {
      val existing = tables[cell.table]
      if (existing == null) {
        val cells = arrayListOf(block)
        tables[cell.table] = cells
        items += DisplayItem.Table(cell.table, cells, i)
      } else existing += block
    } else items += DisplayItem.Single(block, i)
    i++
  }
  return items
}

/**
 * Palette index per sender on the left, by first appearance (cycling is left to the caller). The
 * right side has one fixed colour, so its senders take no index.
 */
fun senderColors(blocks: List<ImageBlock>): Map<String, Int> {
  val result = LinkedHashMap<String, Int>()
  blocks.forEach { block ->
    val message = block.message
    if (message?.side == MessageSide.LEFT) result.getOrPut(message.sender) { result.size }
  }
  return result
}
