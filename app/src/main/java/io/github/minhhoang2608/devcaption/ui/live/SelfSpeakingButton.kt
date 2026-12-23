package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** Press-and-hold button of the control bar: held pauses listening, release or cancel resumes. */
@Composable
fun SelfSpeakingButton(
  held: Boolean,
  onHold: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val currentOnHold by rememberUpdatedState(onHold)
  val currentHeld by rememberUpdatedState(held)
  DisposableEffect(Unit) { onDispose { if (currentHeld) currentOnHold(false) } }
  val status = stringResource(R.string.live_self_speaking_status)
  val colors = LocalDevCaptionColors.current
  ControlItem(
    stringResource(if (held) R.string.live_self_speaking_held else R.string.live_self_speaking),
    modifier
      .testTag("live_self_speaking")
      .semantics(mergeDescendants = true) {
        role = Role.Button
        if (!enabled) disabled()
        if (held) stateDescription = status
      }
      .pointerInput(enabled) {
        if (enabled) {
          detectTapGestures(
            onPress = {
              currentOnHold(true)
              tryAwaitRelease()
              currentOnHold(false)
            }
          )
        }
      },
    container = if (held) colors.warning else Color.Transparent,
    content =
      when {
        held -> colors.onWarning
        enabled -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
      },
  ) {
    Icon(
      painterResource(R.drawable.ic_tab_live),
      contentDescription = null,
      modifier = Modifier.size(24.dp),
      tint = it,
    )
  }
}
