package io.github.minhhoang2608.devcaption.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

private const val DIMMED_ALPHA = 0.45f

/**
 * The main action of a screen or dialog: a pill with the 100° gradient of the design. [dimmed] is
 * only the look, so a disabled button can keep its full colour while work is running.
 */
@Composable
internal fun GradientPillButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  @DrawableRes icon: Int? = null,
  enabled: Boolean = true,
  dimmed: Boolean = !enabled,
  iconModifier: Modifier = Modifier,
) {
  val colors = LocalDevCaptionColors.current
  Button(
    onClick = onClick,
    modifier =
      modifier.heightIn(min = 48.dp).alpha(if (dimmed) DIMMED_ALPHA else 1f).drawBehind {
        val (start, end) = cssGradientLine(100f, size)
        drawRoundRect(
          Brush.linearGradient(listOf(colors.gradStart, colors.gradEnd), start = start, end = end),
          cornerRadius = CornerRadius(size.height / 2),
        )
      },
    enabled = enabled,
    shape = PillShape,
    colors =
      ButtonDefaults.buttonColors(
        containerColor = Color.Transparent,
        contentColor = colors.onGrad,
        disabledContainerColor = Color.Transparent,
        disabledContentColor = colors.onGrad,
      ),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
  ) {
    if (icon != null) {
      Icon(painterResource(icon), contentDescription = null, modifier = iconModifier.size(20.dp))
      Spacer(Modifier.width(8.dp))
    }
    // The mockups use the body font on buttons, not the heading one.
    Text(
      text,
      style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
      textAlign = TextAlign.Center,
    )
  }
}
