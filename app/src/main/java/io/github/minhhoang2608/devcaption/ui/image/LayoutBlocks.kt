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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.ui.theme.BodyFontFamily
import io.github.minhhoang2608.devcaption.ui.theme.CodeTextStyle
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

private val SmallBlockShape = RoundedCornerShape(12.dp)
private val SmallTextStyle =
  TextStyle(fontFamily = BodyFontFamily, fontSize = 12.sp, lineHeight = 17.4.sp)

/** Draws the blocks as the page looked: headings, lists, chat bubbles, code, tables, UI labels. */
@Composable
fun LayoutBlocks(blocks: List<ImageBlock>) {
  val senders = senderColors(blocks)
  groupForDisplay(blocks).forEach { item ->
    when (item) {
      is DisplayItem.Run -> MessageRun(item, senders)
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
    else -> BodyText(block.translation ?: block.text, "image_block_$i")
  }
}

@Composable
private fun BodyText(text: String, tag: String) =
  CodeAwareText(
    text,
    MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.3.sp),
    MaterialTheme.colorScheme.onSurface,
    Modifier.testTag(tag),
  )

@Composable
private fun HeadingBlock(block: ImageBlock, i: Int) {
  val level = (block.level ?: 1).coerceIn(1, 3)
  val size =
    when (level) {
      1 -> 20f
      2 -> 17f
      else -> 15f
    }
  CodeAwareText(
    block.translation ?: block.text,
    MaterialTheme.typography.bodyMedium.copy(
      fontSize = size.sp,
      lineHeight = (size * 1.3f).sp,
      fontWeight = FontWeight.Bold,
    ),
    MaterialTheme.colorScheme.onSurface,
    Modifier.semantics { heading() }.testTag("image_heading_${level}_$i"),
  )
}

@Composable
private fun ListItemBlock(block: ImageBlock, i: Int) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(Modifier.widthIn(min = 14.dp)) { BodyText(block.marker.orEmpty(), "image_marker_$i") }
    BodyText(block.translation ?: block.text, "image_block_$i")
  }
}

/** Always the text as it was read, never a translation. */
@Composable
private fun CodeBlock(block: ImageBlock, i: Int) {
  Text(
    block.text,
    style = CodeTextStyle.copy(fontSize = 12.sp),
    color = MaterialTheme.colorScheme.onSurface,
    softWrap = false,
    modifier =
      Modifier.fillMaxWidth()
        .clip(SmallBlockShape)
        .background(LocalDevCaptionColors.current.codeBg)
        .horizontalScroll(rememberScrollState())
        .padding(12.dp)
        .testTag("image_code_$i"),
  )
}

@Composable
private fun UiLabelBlock(block: ImageBlock, i: Int) {
  Column(
    Modifier.fillMaxWidth()
      .background(LocalDevCaptionColors.current.codeBg, SmallBlockShape)
      .padding(horizontal = 12.dp, vertical = 8.dp)
  ) {
    BodyText(block.translation ?: block.text, "image_ui_$i")
    Text(
      block.text,
      Modifier.testTag("image_ui_original_$i"),
      style = SmallTextStyle,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun TableBlock(table: DisplayItem.Table) {
  val rows = table.cells.groupBy { it.cell?.row ?: 0 }.toSortedMap()
  val colors = LocalDevCaptionColors.current
  Column(
    Modifier.fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .testTag("image_table_${table.table}")
  ) {
    rows.values.forEachIndexed { r, cells ->
      Row(Modifier.height(IntrinsicSize.Min)) {
        cells
          .sortedBy { it.cell?.col ?: 0 }
          .forEach { cell ->
            Text(
              cell.translation ?: cell.text,
              style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = if (r == 0) FontWeight.Bold else null,
              modifier =
                Modifier.widthIn(min = 80.dp)
                  .fillMaxHeight()
                  .background(if (r == 0) colors.codeBg else Color.Transparent)
                  .border(1.dp, colors.divider)
                  .padding(horizontal = 8.dp, vertical = 6.dp),
            )
          }
      }
    }
  }
}

/** Background of a chat bubble and the colour of the name and time on it. */
internal data class BubbleColors(val background: Color, val label: Color)

/** [order] is the place of the sender among the people on the left ([senderColors]). */
internal fun bubbleColors(
  side: MessageSide,
  order: Int,
  colors: DevCaptionColors,
  scheme: ColorScheme,
): BubbleColors {
  if (side == MessageSide.RIGHT) {
    return BubbleColors(scheme.primaryContainer, scheme.onPrimaryContainer)
  }
  return when (order % 4) {
    0 -> BubbleColors(colors.containerAlt, colors.onContainerAlt)
    1 -> BubbleColors(colors.success, colors.onSuccess)
    2 -> BubbleColors(colors.warning, colors.onWarning)
    else -> BubbleColors(colors.alert, colors.onAlert)
  }
}

@Composable
private fun MessageRun(run: DisplayItem.Run, senders: Map<String, Int>) {
  val info = checkNotNull(run.messages.first().message)
  val look =
    bubbleColors(
      info.side,
      senders[info.sender] ?: 0,
      LocalDevCaptionColors.current,
      MaterialTheme.colorScheme,
    )
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val maxBubble = maxWidth * 0.82f
    Column(
      Modifier.fillMaxWidth(),
      horizontalAlignment = if (info.side == MessageSide.RIGHT) Alignment.End else Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      run.messages.forEachIndexed { k, msg ->
        val i = run.start + k
        val name = info.sender.takeIf { k == 0 }
        val time = msg.message?.timeLine?.text
        Column(
          // The tag is outside the padding, so its bounds are those of the bubble.
          Modifier.testTag("image_msg_$i")
            .widthIn(max = maxBubble)
            .background(look.background, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
          if (name != null || time != null) BubbleHeader(name, time, look.label, i)
          BodyText(msg.translation ?: msg.text, "image_msg_text_$i")
        }
      }
    }
  }
}

@Composable
private fun BubbleHeader(name: String?, time: String?, color: Color, i: Int) {
  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    name?.let {
      Text(
        it,
        Modifier.weight(1f, fill = false).testTag("image_msg_name_$i"),
        style = SmallTextStyle,
        fontWeight = FontWeight.Bold,
        color = color,
      )
    }
    time?.let {
      Text(it, Modifier.testTag("image_msg_time_$i"), style = SmallTextStyle, color = color)
    }
  }
}
