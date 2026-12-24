package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.floatingShadow

/** Sits above the tab bar while a minimised session runs (mockup LiveMiniBar). */
@Composable
fun ListeningBar(
  elapsedSeconds: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  paused: Boolean = false,
) {
  val content = MaterialTheme.colorScheme.inverseOnSurface
  val text = MaterialTheme.typography.labelLarge
  val motion = LocalMotion.current
  val shown = remember { Animatable(0f) }
  LaunchedEffect(Unit) { shown.animateTo(1f, motion.enter(MotionTokens.LISTENING_BAR_MS)) }
  Row(
    modifier
      .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
      .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
      .graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * MotionTokens.ListeningBarRise.toPx()
      }
      .fillMaxWidth()
      .testTag("listening_bar")
      .floatingShadow(RoundedCornerShape(26.dp))
      .clip(RoundedCornerShape(26.dp))
      .background(MaterialTheme.colorScheme.inverseSurface)
      .clickable(role = Role.Button, onClick = onClick)
      .heightIn(min = 52.dp)
      .padding(horizontal = 18.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(painterResource(R.drawable.ic_tab_live), null, Modifier.size(20.dp), content)
    Text(
      stringResource(if (paused) R.string.live_paused_short else R.string.live_listening),
      modifier = Modifier.weight(1f),
      style = text,
      color = content,
    )
    Text(
      formatElapsed(elapsedSeconds),
      modifier = Modifier.testTag("listening_bar_timer"),
      style = text.copy(fontFeatureSettings = "tnum"),
      color = content,
      maxLines = 1,
    )
    Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp), content)
  }
}
