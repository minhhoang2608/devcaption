package io.github.minhhoang2608.devcaption.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

/** Nothing here yet: an icon in a circle, a title, one sentence and an optional [action]. */
@Composable
internal fun EmptyState(
  @DrawableRes icon: Int,
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  action: @Composable () -> Unit = {},
) {
  val scheme = MaterialTheme.colorScheme
  val containerAlt = LocalDevCaptionColors.current.containerAlt
  Column(
    modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 24.dp, vertical = 40.dp)
      .padding(bottom = LocalShellBottomInset.current),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      Modifier.size(104.dp).drawBehind {
        val (start, end) = cssGradientLine(135f, size)
        drawCircle(
          Brush.linearGradient(
            listOf(scheme.primaryContainer, containerAlt),
            start = start,
            end = end,
          )
        )
      },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painterResource(icon),
        contentDescription = null,
        tint = scheme.onPrimaryContainer,
        modifier = Modifier.size(48.dp),
      )
    }
    Text(
      title,
      style = MaterialTheme.typography.titleLarge,
      color = scheme.onSurface,
      textAlign = TextAlign.Center,
      modifier = Modifier.semantics { heading() },
    )
    Text(
      body,
      style = MaterialTheme.typography.bodyMedium,
      color = scheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(max = 280.dp),
    )
    action()
  }
}
