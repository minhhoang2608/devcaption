package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem

/**
 * The top while listening (mockup Live): minimise, timer, chips and the place of the thin status
 * bar. Its height does not depend on the status, so the captions below stay where they are.
 */
@Composable
internal fun LiveHeader(
  state: LiveUiState,
  onMinimise: () -> Unit,
  modifier: Modifier = Modifier,
  onResume: () -> Unit = {},
) {
  // A lost connection is told first; another tap on the chip brings the reason back.
  var reasonOpen by
    remember(state.showReconnectBar, state.showOfflineLabel) { mutableStateOf(false) }
  val onOffline = { reasonOpen = !reasonOpen }
  Column(modifier.fillMaxWidth()) {
    if (largeFont()) {
      Column(
        Modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MinimiseButton(onMinimise)
          SessionTimer(state.timerLabel, state.paused)
        }
        StatusChipLine(
          state,
          reasonOpen,
          onOffline,
          onResume,
          Modifier.fillMaxWidth().padding(start = 8.dp),
        )
      }
    } else {
      Row(
        // 64dp as in the mockup; two lines of chips fit into it.
        Modifier.heightIn(min = 64.dp)
          .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MinimiseButton(onMinimise)
        SessionTimer(state.timerLabel, state.paused)
        StatusChips(state, onOffline, Modifier.weight(1f))
      }
      // A speech error has its own bar here, and there is at most one bar.
      if (state.speechError == null) StatusBarSlot(state, reasonOpen, onResume)
    }
  }
}

/** Leaves the captions for the previous tab; the session goes on. */
@Composable
private fun MinimiseButton(onClick: () -> Unit) {
  IconButton(onClick, Modifier.size(48.dp).testTag("live_minimise")) {
    Icon(
      painterResource(R.drawable.ic_arrow_down),
      stringResource(R.string.live_minimise),
      tint = MaterialTheme.colorScheme.onBackground,
    )
  }
}

@Composable
private fun SessionTimer(label: String, paused: Boolean) {
  Text(
    label,
    modifier = Modifier.testTag("live_timer"),
    // Digits of one width, so the chips do not move every second.
    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
    color = timerColor(paused),
    maxLines = 1,
  )
}

/** The timer is muted while paused: it does not run. */
@Composable
internal fun timerColor(paused: Boolean) =
  if (paused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground

/** The captions and the control bar while listening (mockup Live). */
@Composable
internal fun LiveRunningContent(
  state: LiveUiState,
  onStop: () -> Unit,
  onTextSize: () -> Unit,
  onSelfSpeaking: (Boolean) -> Unit,
  onSpeakerClick: (Int) -> Unit,
  audioLevel: () -> Float,
  modifier: Modifier = Modifier,
  onHiddenClick: (LiveCaptionItem.Hidden) -> Unit = {},
) {
  Column(modifier.fillMaxWidth()) {
    Box(
      Modifier.weight(1f)
        .fillMaxWidth()
        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
        .testTag("live_captions_slot")
    ) {
      CaptionList(
        state.captionItems,
        state.captionSizeViSp,
        state.captionSizeEnSp,
        speakers = state.speakers,
        showLatency = state.showLatency,
        onSpeakerClick = onSpeakerClick,
        onHiddenClick = onHiddenClick,
      )
    }
    if (state.showSelfSpeakingStatus) {
      Text(
        stringResource(R.string.live_self_speaking_status),
        modifier =
          Modifier.padding(start = 68.dp, end = 28.dp, bottom = 14.dp)
            .testTag("live_self_speaking_status"),
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontSize = 16.sp,
            lineHeight = 23.sp,
            fontStyle = FontStyle.Italic,
          ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    LiveControlBar(
      state,
      audioLevel = audioLevel,
      onStop = onStop,
      onTextSize = onTextSize,
      onSelfSpeaking = onSelfSpeaking,
      modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
    )
  }
}
