package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** The top row while listening (mockup Live): minimise, timer, speech source, LLM calls left. */
@Composable
internal fun LiveTopRow(state: LiveUiState, onMinimise: () -> Unit, modifier: Modifier = Modifier) {
  val row =
    modifier
      .fillMaxWidth()
      .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
      .heightIn(min = 48.dp)
  if (largeFont()) {
    Column(row, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MinimiseButton(onMinimise)
        SessionTimer(state.timerLabel)
      }
      StatusChips(state, Alignment.Start, Modifier.fillMaxWidth().padding(start = 8.dp))
    }
  } else {
    Row(
      row,
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MinimiseButton(onMinimise)
      SessionTimer(state.timerLabel)
      StatusChips(state, Alignment.End, Modifier.weight(1f))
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
private fun SessionTimer(label: String) {
  Text(
    label,
    modifier = Modifier.testTag("live_timer"),
    // Digits of one width, so the chips do not move every second.
    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
    color = MaterialTheme.colorScheme.onBackground,
    maxLines = 1,
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusChips(state: LiveUiState, align: Alignment.Horizontal, modifier: Modifier) {
  if (!state.showStat) return
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  FlowRow(
    modifier.testTag("live_stat"),
    horizontalArrangement = Arrangement.spacedBy(8.dp, align),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Chip(
      stringResource(
        if (state.showSonioxLabel) R.string.live_using_soniox else R.string.live_engine_deepgram
      ),
      if (state.showSonioxLabel) "live_soniox_label" else "live_engine_label",
      colors.containerAlt,
      colors.onContainerAlt,
    )
    if (state.showOfflineLabel) {
      Chip(
        offlineText(state.offlineReason),
        "live_offline_label",
        scheme.primaryContainer,
        scheme.onPrimaryContainer,
      )
    } else if (state.showRemainingLlm) {
      Chip(
        stringResource(R.string.live_llm_remaining, state.remainingLlmCalls ?: 0),
        "live_llm_remaining",
        scheme.primaryContainer,
        scheme.onPrimaryContainer,
      )
    }
  }
}

@Composable
private fun Chip(text: String, tag: String, container: Color, content: Color) {
  Text(
    text,
    modifier =
      Modifier.testTag(tag)
        // A pill with one line of text, a rounded box with more.
        .background(container, RoundedCornerShape(16.dp))
        .padding(horizontal = 11.dp, vertical = 4.dp),
    style = MaterialTheme.typography.labelMedium,
    color = content,
  )
}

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
) {
  Column(modifier.fillMaxWidth()) {
    Box(
      Modifier.weight(1f)
        .fillMaxWidth()
        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
        .testTag("live_captions_slot")
    ) {
      CaptionList(
        state.captions,
        state.captionSizeViSp,
        state.captionSizeEnSp,
        speakers = state.speakers,
        showLatency = state.showLatency,
        onSpeakerClick = onSpeakerClick,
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

@Composable
private fun offlineText(reason: LiveWarning?): String {
  val res =
    when (reason) {
      LiveWarning.PerMinuteLimit -> R.string.live_offline_per_minute
      LiveWarning.DailyCap -> R.string.live_offline_daily_cap
      LiveWarning.OfflineOnly -> R.string.live_offline_only
      LiveWarning.NoKey -> R.string.live_offline_no_key
      LiveWarning.InvalidKey -> R.string.live_offline_invalid_key
      LiveWarning.Timeout -> R.string.live_offline_timeout
      LiveWarning.ModelError -> R.string.live_offline_model_error
      LiveWarning.OfflinePackMissing -> R.string.live_offline_pack_missing
      null -> R.string.live_using_offline
    }
  return stringResource(res)
}
