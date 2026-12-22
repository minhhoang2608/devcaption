package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.translate.withInlineCode

/** Draws the blocks as the page looked: headings, lists, chat bubbles, code, tables, UI labels. */
@Composable
fun LayoutBlocks(blocks: List<ImageBlock>) {
  val speakers = senderColors(blocks)
  groupForDisplay(blocks).forEach { item ->
    when (item) {
      is DisplayItem.Run -> MessageRun(item, speakers)
      is DisplayItem.Table -> TableBlock(item)
      is DisplayItem.Single -> SingleBlock(item.block, item.start)
    }
  }
}

@Composable
private fun SingleBlock(block: ImageBlock, i: Int) {
  when (block.type) {
    BlockType.HEADING -> HeadingBlock(block, i)
    BlockType.LIST_ITEM -> ListItemBlock(block, i)
    BlockType.CODE -> CodeBlock(block, i)
    BlockType.UI -> UiLabelBlock(block, i)
    else -> ParagraphBlock(block, i, "image_block_$i")
  }
}

@Composable
private fun BodyText(text: String, tag: String, size: Float = 14f, bold: Boolean = false) {
  val colors = LocalDevCaptionColors.current
  val code = remember(text) { ProtectedSegments.protectedRanges(text) }
  Text(
    withInlineCode(text, colors, code, MaterialTheme.colorScheme.onSurface),
    fontSize = size.sp,
    fontWeight = if (bold) FontWeight.Bold else null,
    modifier = Modifier.testTag(tag),
  )
}

@Composable
internal fun HeadingBlock(block: ImageBlock, i: Int) {
  val level = (block.level ?: 1).coerceIn(1, 3)
  val size =
    when (level) {
      1 -> 20f
      2 -> 17f
      else -> 15f
    }
  BodyText(block.translation ?: block.text, "image_heading_${level}_$i", size, bold = true)
}

@Composable
internal fun ParagraphBlock(block: ImageBlock, i: Int, tag: String = "image_block_$i") {
  Box(Modifier.fillMaxWidth()) { BodyText(block.translation ?: block.text, tag) }
}

@Composable
internal fun ListItemBlock(block: ImageBlock, i: Int) {
  Row(Modifier.fillMaxWidth()) {
    Text(
      block.marker.orEmpty(),
      fontSize = 14.sp,
      modifier = Modifier.width(18.dp).testTag("image_marker_$i"),
    )
    BodyText(block.translation ?: block.text, "image_block_$i")
  }
}

@Composable
internal fun CodeBlock(block: ImageBlock, i: Int) {
  Text(
    block.text,
    fontFamily = FontFamily.Monospace,
    fontSize = 12.sp,
    softWrap = false,
    modifier =
      Modifier.fillMaxWidth()
        .background(LocalDevCaptionColors.current.codeBg, RoundedCornerShape(8.dp))
        .horizontalScroll(rememberScrollState())
        .padding(10.dp)
        .testTag("image_code_$i"),
  )
}

@Composable
internal fun UiLabelBlock(block: ImageBlock, i: Int) {
  Column(
    Modifier.fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
      .padding(horizontal = 10.dp, vertical = 6.dp)
  ) {
    Text(
      block.translation ?: block.text,
      fontSize = 14.sp,
      modifier = Modifier.testTag("image_ui_$i"),
    )
    Text(
      block.text,
      fontSize = 12.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.testTag("image_ui_original_$i"),
    )
  }
}

@Composable
internal fun TableBlock(table: DisplayItem.Table) {
  val rows = table.cells.groupBy { it.cell?.row ?: 0 }.toSortedMap()
  val outline = MaterialTheme.colorScheme.outline
  Column(
    Modifier.fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .testTag("image_table_${table.table}")
  ) {
    rows.entries.forEachIndexed { r, (_, cells) ->
      Row(Modifier.height(IntrinsicSize.Min)) {
        cells
          .sortedBy { it.cell?.col ?: 0 }
          .forEach { cell ->
            val bg =
              if (r == 0) MaterialTheme.colorScheme.surfaceVariant
              else androidx.compose.ui.graphics.Color.Transparent
            Text(
              cell.translation ?: cell.text,
              fontSize = 14.sp,
              fontWeight = if (r == 0) FontWeight.Bold else null,
              modifier =
                Modifier.widthIn(min = 80.dp)
                  .background(bg)
                  .border(1.dp, outline)
                  .padding(horizontal = 8.dp, vertical = 6.dp),
            )
          }
      }
    }
  }
}

@Composable
internal fun MessageRun(run: DisplayItem.Run, speakers: Map<String, Int>) {
  val colors = LocalDevCaptionColors.current
  val first = run.messages.first()
  val info = checkNotNull(first.message)
  val right = info.side == MessageSide.RIGHT
  val speaker = colors.speakers[(speakers[info.sender] ?: 0) % colors.speakers.size]
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val maxBubble = maxWidth * 0.82f
    Column(
      Modifier.fillMaxWidth(),
      horizontalAlignment = if (right) Alignment.End else Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        info.sender,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = speaker,
        modifier = Modifier.testTag("image_msg_name_${run.start}"),
      )
      run.messages.forEachIndexed { k, msg ->
        val i = run.start + k
        Column(
          Modifier.widthIn(max = maxBubble)
            .background(
              if (right) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceVariant,
              RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = if (right) "image_msg_right" else "image_msg_left" }
            .testTag("image_msg_$i")
        ) {
          BodyText(msg.translation ?: msg.text, "image_msg_text_$i")
          msg.message?.timeLine?.let {
            Text(
              it.text,
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.testTag("image_msg_time_$i"),
            )
          }
        }
      }
    }
  }
}
