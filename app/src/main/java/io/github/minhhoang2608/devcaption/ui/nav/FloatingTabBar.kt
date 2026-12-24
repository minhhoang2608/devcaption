package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine
import io.github.minhhoang2608.devcaption.ui.theme.floatingShadow

private val TabGap = 2.dp
private val PillRadius = 22.dp
private val BarShape = RoundedCornerShape(28.dp)

/** Floating rounded bottom bar with the four top-level tabs (design README § Thành phần chung). */
@Composable
fun FloatingTabBar(
  selected: TopLevelTab,
  onSelect: (TopLevelTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extra = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  val position =
    animateFloatAsState(
      selected.ordinal.toFloat(),
      LocalMotion.current.move(MotionTokens.SELECT_MS),
      label = "tab pill",
    )
  Box(
    modifier
      .navigationBarsPadding()
      .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
      .fillMaxWidth()
      .testTag("tab_bar")
      .floatingShadow(BarShape)
      .background(extra.surface, BarShape)
      .border(1.dp, extra.divider, BarShape)
      .padding(6.dp)
  ) {
    // The pill is as wide as one tab. It is drawn once and its layer slides.
    Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.spacedBy(TabGap)) {
      Box(
        Modifier.weight(1f)
          .fillMaxHeight()
          .graphicsLayer { translationX = position.value * (size.width + TabGap.toPx()) }
          .testTag("tab_pill")
          .drawWithCache {
            val (start, end) = cssGradientLine(100f, size)
            val brush =
              Brush.linearGradient(
                listOf(scheme.primaryContainer, extra.containerAlt),
                start = start,
                end = end,
              )
            onDrawBehind { drawRoundRect(brush, cornerRadius = CornerRadius(PillRadius.toPx())) }
          }
      )
      repeat(TopLevelTab.entries.size - 1) { Spacer(Modifier.weight(1f)) }
    }
    Tabs(selected, onSelect)
  }
}

@Composable
private fun Tabs(selected: TopLevelTab, onSelect: (TopLevelTab) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(TabGap),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TopLevelTab.entries.forEach { tab ->
      val isSelected = tab == selected
      Box(
        Modifier.weight(1f)
          .heightIn(min = 56.dp)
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
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}
