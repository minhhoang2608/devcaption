package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

/** The image was read but has no text: what to try next and a way to pick another image. */
@Composable
internal fun ImageNoText(onPickAnother: () -> Unit) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  Column(
    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      Modifier.size(104.dp).drawBehind {
        val (start, end) = cssGradientLine(135f, size)
        drawCircle(
          Brush.linearGradient(
            listOf(scheme.primaryContainer, colors.containerAlt),
            start = start,
            end = end,
          )
        )
      },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painterResource(R.drawable.ic_image),
        contentDescription = null,
        tint = scheme.onPrimaryContainer,
        modifier = Modifier.size(48.dp),
      )
    }
    Text(
      stringResource(R.string.image_no_text),
      style = MaterialTheme.typography.titleLarge,
      color = scheme.onSurface,
      textAlign = TextAlign.Center,
      modifier = Modifier.testTag("image_no_text"),
    )
    Text(
      stringResource(R.string.image_no_text_hint),
      style = MaterialTheme.typography.bodyMedium,
      color = scheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(max = 280.dp).testTag("image_no_text_hint"),
    )
    GradientPillButton(
      stringResource(R.string.image_pick_other),
      onPickAnother,
      Modifier.testTag("image_pick_other"),
      icon = R.drawable.ic_image,
    )
  }
}
