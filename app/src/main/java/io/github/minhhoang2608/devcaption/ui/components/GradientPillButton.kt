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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

/** The main action of a screen or dialog: a pill with the 100° gradient of the design. */
@Composable
internal fun GradientPillButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  @DrawableRes icon: Int? = null,
) {
  val colors = LocalDevCaptionColors.current
  Button(
    onClick = onClick,
    modifier =
      modifier.heightIn(min = 48.dp).drawBehind {
        val (start, end) = cssGradientLine(100f, size)
        drawRoundRect(
          Brush.linearGradient(listOf(colors.gradStart, colors.gradEnd), start = start, end = end),
          cornerRadius = CornerRadius(size.height / 2),
        )
      },
    shape = PillShape,
    colors =
      ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = colors.onGrad),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
  ) {
    if (icon != null) {
      Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(8.dp))
    }
    Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
  }
}
