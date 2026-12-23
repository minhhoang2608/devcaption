package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

private val TabGap = 2.dp
private val PillRadius = 22.dp

/** Floating rounded bottom bar with the four top-level tabs (design README § Thành phần chung). */
@Composable
fun FloatingTabBar(
  selected: TopLevelTab,
  onSelect: (TopLevelTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extra = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  val position by
    animateFloatAsState(
      selected.ordinal.toFloat(),
      LocalMotion.current.move(MotionTokens.SELECT_MS),
      label = "tab pill",
    )
  Row(
    modifier
      .navigationBarsPadding()
      .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
      .fillMaxWidth()
      .background(extra.surface, RoundedCornerShape(28.dp))
      .padding(6.dp)
      .drawBehind {
        val gap = TabGap.toPx()
        val count = TopLevelTab.entries.size
        val pill = Size((size.width - gap * (count - 1)) / count, size.height)
        val (start, end) = cssGradientLine(100f, pill)
        // Read here, so sliding only redraws.
        translate(left = position * (pill.width + gap)) {
          drawRoundRect(
            Brush.linearGradient(
              listOf(scheme.primaryContainer, extra.containerAlt),
              start = start,
              end = end,
            ),
            size = pill,
            cornerRadius = CornerRadius(PillRadius.toPx()),
          )
        }
      },
    horizontalArrangement = Arrangement.spacedBy(TabGap),
  ) {
    TopLevelTab.entries.forEach { tab ->
      val isSelected = tab == selected
      Box(
        Modifier.weight(1f)
          .height(56.dp)
          .clip(RoundedCornerShape(PillRadius))
          .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })
          .testTag(tab.testTag),
        contentAlignment = Alignment.Center,
      ) {
        val color = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(painterResource(tab.icon), contentDescription = null, Modifier.size(24.dp), color)
          Text(
            stringResource(tab.label),
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
          )
        }
      }
    }
  }
}
