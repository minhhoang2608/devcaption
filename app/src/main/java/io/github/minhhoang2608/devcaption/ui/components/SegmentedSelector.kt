package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

/** One choice of a [SegmentedSelector]. */
data class Segment<T>(val value: T, val label: String, val testTag: String)

private val ThumbRadius = 22.dp

/**
 * The two or three equal parts with a sliding thumb from the design. [label] names the group for
 * TalkBack. The parts grow with the font size instead of cutting their text. [trackColor] is
 * `surface` when the selector lies on the app background instead of on a card. TalkBack. The parts
 * grow with the font size instead of cutting their text. The default [containerColor] is for a
 * selector inside a card; on the app background use `surface`.
 */
@Composable
fun <T> SegmentedSelector(
  label: String,
  segments: List<Segment<T>>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  trackColor: Color = LocalDevCaptionColors.current.codeBg,
  containerColor: Color = LocalDevCaptionColors.current.codeBg,
) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  val index = segments.indexOfFirst { it.value == selected }.coerceAtLeast(0)
  val position by
    animateFloatAsState(
      index.toFloat(),
      LocalMotion.current.move(MotionTokens.SELECT_MS),
      label = "thumb",
    )
  Row(
    modifier
      .fillMaxWidth()
      .background(trackColor, RoundedCornerShape(26.dp))
      .background(containerColor, RoundedCornerShape(26.dp))
      .padding(4.dp)
      .height(IntrinsicSize.Min)
      .drawBehind {
        val thumb = Size(size.width / segments.size, size.height)
        val (start, end) = cssGradientLine(100f, thumb)
        // Read here, so sliding only redraws.
        translate(left = position * thumb.width) {
          drawRoundRect(
            Brush.linearGradient(
              listOf(scheme.primaryContainer, colors.containerAlt),
              start = start,
              end = end,
            ),
            size = thumb,
            cornerRadius = CornerRadius(ThumbRadius.toPx()),
          )
        }
      }
      .selectableGroup()
      .semantics { contentDescription = label }
  ) {
    segments.forEach { segment ->
      val isSelected = segment.value == selected
      Box(
        Modifier.weight(1f)
          .fillMaxHeight()
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(ThumbRadius))
          .selectable(
            selected = isSelected,
            role = Role.RadioButton,
            onClick = { onSelect(segment.value) },
          )
          .testTag(segment.testTag),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          segment.label,
          style = MaterialTheme.typography.labelLarge,
          color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
