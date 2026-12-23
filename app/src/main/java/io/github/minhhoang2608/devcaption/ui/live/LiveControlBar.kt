package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens

/** How much the ring grows at the loudest level: scale 1 to 1.28 (design README § Chuyển động). */
private const val RING_GROWTH = 0.28f

internal fun ringScale(level: Float): Float = 1f + RING_GROWTH * level.coerceIn(0f, 1f)

/** "Cỡ chữ", the round stop button and "Tôi đang nói" at the bottom while a session runs. */
@Composable
internal fun LiveControlBar(
  state: LiveUiState,
  audioLevel: () -> Float,
  onStop: () -> Unit,
  onTextSize: () -> Unit,
  onSelfSpeaking: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier
      .fillMaxWidth()
      .testTag("live_control_bar")
      .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(32.dp))
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Two sides of equal weight keep the stop button in the middle, also when a side is empty.
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      ControlItem(
        stringResource(R.string.live_text_size),
        Modifier.testTag("live_text_size").clickable(role = Role.Button, onClick = onTextSize),
      ) {
        Text(
          stringResource(R.string.live_text_size_sample),
          modifier = Modifier.clearAndSetSemantics {},
          style = MaterialTheme.typography.titleLarge.copy(lineHeight = 24.sp),
          color = it,
        )
      }
    }
    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
      LevelRing { state.copy(audioLevel = audioLevel()).ringLevel }
      StopButton(onStop)
    }
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
      if (state.showSelfSpeakingButton) {
        SelfSpeakingButton(
          held = state.showSelfSpeakingStatus,
          onHold = onSelfSpeaking,
          enabled = state.selfSpeakingEnabled,
        )
      }
    }
  }
}

/** An icon above its label. [modifier] is applied inside the rounded shape. */
@Composable
internal fun ControlItem(
  label: String,
  modifier: Modifier = Modifier,
  container: Color = Color.Transparent,
  content: Color = MaterialTheme.colorScheme.onSurface,
  icon: @Composable (Color) -> Unit,
) {
  Column(
    Modifier.widthIn(max = if (largeFont()) Dp.Unspecified else 104.dp)
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .background(container)
      .then(modifier)
      .heightIn(min = 64.dp),
    verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    icon(content)
    Text(
      label,
      style = MaterialTheme.typography.labelMedium,
      color = content,
      textAlign = TextAlign.Center,
    )
  }
}

/** Reads [level] in its own scope, so only the ring recomposes when the level changes. */
@Composable
private fun LevelRing(level: () -> Float) {
  val scale =
    animateFloatAsState(
      ringScale(level()),
      LocalMotion.current.move(MotionTokens.LEVEL_MS),
      label = "mic level",
    )
  Box(
    Modifier.size(68.dp)
      .graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
      }
      .testTag("live_level")
      .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
  )
}

@Composable
private fun StopButton(onStop: () -> Unit) {
  val name = stringResource(R.string.live_stop)
  Box(
    Modifier.size(64.dp)
      .testTag("live_start_stop")
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.inverseSurface)
      .clickable(role = Role.Button, onClick = onStop)
      .semantics { contentDescription = name },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painterResource(R.drawable.ic_stop),
      contentDescription = null,
      modifier = Modifier.size(32.dp),
      tint = MaterialTheme.colorScheme.inverseOnSurface,
    )
  }
}
