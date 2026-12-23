package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

private const val DIMMED_ALPHA = 0.45f

/** The main action of a screen: a pill with the 100° gradient. [dimmed] is only the look. */
@Composable
internal fun GradientButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  dimmed: Boolean = !enabled,
) {
  val colors = LocalDevCaptionColors.current
  Box(
    modifier
      .heightIn(min = 48.dp)
      .alpha(if (dimmed) DIMMED_ALPHA else 1f)
      .clip(PillShape)
      .drawBehind {
        val (start, end) = cssGradientLine(100f, size)
        drawRect(Brush.linearGradient(listOf(colors.gradStart, colors.gradEnd), start, end))
      }
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .padding(horizontal = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, color = colors.onGrad, fontSize = 15.sp, fontWeight = FontWeight.Bold)
  }
}
