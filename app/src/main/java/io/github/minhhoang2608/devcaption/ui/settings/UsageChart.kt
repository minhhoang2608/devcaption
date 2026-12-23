package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

private val MaxBarHeight = 126.dp
private val MinBarHeight = 6.dp

/** Room for a label such as "17/12" or "1.000"; it grows with the font size. */
private val MinColumnWidth = 38.sp

/** Height of a bar next to the busiest day. A day with few calls still shows; an unused one not. */
internal fun barHeight(calls: Int, max: Int): Dp =
  if (calls <= 0 || max <= 0) 0.dp
  else (MaxBarHeight * (calls.toFloat() / max)).coerceAtLeast(MinBarHeight)

/** Start and end colour of a bar: today has the strong colour of the main button. */
internal fun barColors(
  isToday: Boolean,
  scheme: ColorScheme,
  colors: DevCaptionColors,
): Pair<Color, Color> =
  if (isToday) colors.gradStart to colors.gradEnd
  else scheme.primaryContainer to scheme.primaryContainer

/**
 * LLM calls of each day. TalkBack reads a summary on the chart and then each day. When the font is
 * too large for seven columns the chart scrolls sideways, starting at today.
 */
@Composable
fun UsageChart(bars: List<UsageBar>, modifier: Modifier = Modifier) {
  val descriptions =
    bars.map { stringResource(R.string.stats_day, it.label, formatDailyCap(it.llmCalls)) }
  val summary = stringResource(R.string.stats_chart_summary, descriptions.joinToString(", "))
  val max = bars.maxOfOrNull { it.llmCalls } ?: 0
  BoxWithConstraints(
    modifier.fillMaxWidth().testTag("usage_chart").semantics { contentDescription = summary }
  ) {
    val minColumn = with(LocalDensity.current) { MinColumnWidth.toDp() }
    // Weights share the exact width, so no rounding pushes a bar out of the card.
    val fits = minColumn * bars.size <= maxWidth
    Row(
      if (fits) Modifier.fillMaxWidth()
      else Modifier.horizontalScroll(rememberScrollState(Int.MAX_VALUE)),
      verticalAlignment = Alignment.Bottom,
    ) {
      bars.forEachIndexed { i, bar ->
        DayColumn(
          bar,
          barHeight(bar.llmCalls, max),
          (if (fits) Modifier.weight(1f) else Modifier.width(minColumn)).clearAndSetSemantics {
            contentDescription = descriptions[i]
            testTag = "usage_day_$i"
          },
        )
      }
    }
  }
}

@Composable
private fun DayColumn(bar: UsageBar, height: Dp, modifier: Modifier) {
  val scheme = MaterialTheme.colorScheme
  val (start, end) = barColors(bar.isToday, scheme, LocalDevCaptionColors.current)
  Column(
    modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      formatDailyCap(bar.llmCalls),
      style = MaterialTheme.typography.bodySmall,
      color = scheme.onSurface,
      maxLines = 1,
      softWrap = false,
    )
    Box(
      Modifier.padding(horizontal = 4.dp)
        .fillMaxWidth()
        .height(height)
        .background(buttonGradient(start, end), RoundedCornerShape(8.dp))
    )
    Text(
      bar.label,
      style = MaterialTheme.typography.bodySmall,
      color = scheme.onSurfaceVariant,
      maxLines = 1,
      softWrap = false,
    )
  }
}

/** The 100° gradient of the main button, for a box of any size. */
private fun buttonGradient(start: Color, end: Color): Brush =
  object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
      val (from, to) = cssGradientLine(100f, size)
      return LinearGradientShader(from, to, listOf(start, end))
    }
  }
