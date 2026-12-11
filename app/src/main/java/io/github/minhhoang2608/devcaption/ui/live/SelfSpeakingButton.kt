package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R

/** Press-and-hold pill: held pauses listening, release or cancel resumes. */
@Composable
fun SelfSpeakingButton(held: Boolean, onHold: (Boolean) -> Unit, modifier: Modifier = Modifier) {
  val currentOnHold by rememberUpdatedState(onHold)
  val currentHeld by rememberUpdatedState(held)
  DisposableEffect(Unit) { onDispose { if (currentHeld) currentOnHold(false) } }
  val label = stringResource(R.string.live_self_speaking)
  val status = stringResource(R.string.live_self_speaking_status)
  val scheme = MaterialTheme.colorScheme
  val content = if (held) scheme.onPrimaryContainer else scheme.onSurface
  val borderColor = if (held) scheme.onPrimaryContainer else scheme.outline
  Column(modifier.fillMaxWidth()) {
    if (held) {
      Text(
        status,
        modifier =
          Modifier.fillMaxWidth().padding(bottom = 6.dp).testTag("live_self_speaking_status"),
        color = scheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
      )
    }
    Box(
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(99.dp))
        .background(if (held) scheme.primaryContainer else Color.Transparent)
        .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(99.dp))
        .testTag("live_self_speaking")
        .semantics {
          contentDescription = label
          if (held) stateDescription = status
        }
        .pointerInput(Unit) {
          detectTapGestures(
            onPress = {
              currentOnHold(true)
              tryAwaitRelease()
              currentOnHold(false)
            }
          )
        },
      contentAlignment = Alignment.Center,
    ) {
      Text(label, color = content, fontWeight = FontWeight.SemiBold)
    }
  }
}
