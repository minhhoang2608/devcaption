package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/**
 * The chips beside the timer. The space of the two widest chips is always taken, so a change of
 * chips never moves the captions.
 */
@Composable
internal fun StatusChips(state: LiveUiState, onOffline: () -> Unit, modifier: Modifier = Modifier) {
  Box(modifier, contentAlignment = Alignment.CenterEnd) {
    ChipFlow {
      ChipSpace(stringResource(R.string.live_using_soniox))
      ChipSpace(stringResource(R.string.live_using_offline))
    }
    if (state.showStat) {
      ChipFlow(Modifier.testTag("live_stat")) {
        EngineChip(state)
        TranslationChip(state, onOffline)
      }
    }
  }
}

/**
 * The whole status at a large font: one line under the timer that scrolls sideways. A bar of its
 * own would take too much of the captions, so the lost connection and the offline reason are chips.
 */
@Composable
internal fun StatusChipLine(
  state: LiveUiState,
  reasonOpen: Boolean,
  onOffline: () -> Unit,
  onResume: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalDevCaptionColors.current
  val scroll = rememberScrollState()
  val reason = state.offlineReason.takeIf { reasonOpen }
  LaunchedEffect(reason, state.showReconnectBar) { scroll.scrollTo(0) }
  Box(modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
    ChipSpace(stringResource(R.string.live_using_offline), singleLine = true)
    if (state.showStat) {
      Row(
        Modifier.horizontalScroll(scroll).testTag("live_stat").heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // The most important first, because the end of the line can be outside the screen.
        if (state.paused) {
          Chip(
            stringResource(R.string.live_notif_resume),
            "live_resume",
            colors.containerAlt,
            colors.onContainerAlt,
            singleLine = true,
            onClick = onResume,
          )
          Chip(
            stringResource(R.string.live_paused),
            "live_paused_bar",
            colors.warning,
            colors.onWarning,
            singleLine = true,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
          )
        } else if (reason != null) {
          Chip(
            offlineText(reason),
            "live_offline_reason",
            colors.warning,
            colors.onWarning,
            singleLine = true,
            onClick = onOffline,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
          )
        } else if (state.showReconnectBar) {
          Chip(
            stringResource(R.string.live_reconnecting),
            "live_reconnect_bar",
            colors.alert,
            colors.onAlert,
            singleLine = true,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
          )
        }
        if (!state.paused) TranslationChip(state, onOffline, singleLine = true)
        EngineChip(state, singleLine = true)
      }
    }
  }
}

/**
 * The thin bar under the top row (mockup LiveReconnecting): the reason of the offline chip after a
 * tap on it, or the lost connection. The space is taken also without a bar, for the same reason as
 * in [StatusChips].
 */
@Composable
internal fun StatusBarSlot(
  state: LiveUiState,
  reasonOpen: Boolean,
  onResume: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalDevCaptionColors.current
  // At least the height of the paused bar with its 48dp button, so it never moves the captions.
  Box(
    modifier
      .padding(horizontal = 12.dp)
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .testTag("live_status_slot")
  ) {
    val texts = LiveWarning.entries.map { offlineText(it) }
    (texts + stringResource(R.string.live_reconnecting)).forEach {
      TextSpace(
        it,
        MaterialTheme.typography.labelLarge,
        Modifier.fillMaxWidth().padding(barPadding),
      )
    }
    val reason = state.offlineReason.takeIf { reasonOpen }
    if (state.paused) {
      PausedBar(onResume)
    } else if (reason != null) {
      ThinBar(
        offlineText(reason),
        colors.warning,
        colors.onWarning,
        Modifier.testTag("live_offline_reason"),
      )
    } else if (state.showReconnectBar) {
      ThinBar(
        stringResource(R.string.live_reconnecting),
        colors.alert,
        colors.onAlert,
        Modifier.testTag("live_reconnect_bar"),
      )
    }
  }
}

private val chipPadding = PaddingValues(horizontal = 11.dp, vertical = 4.dp)
private val barPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)

/** Takes the space of a [Chip] with [text]. */
@Composable
private fun ChipSpace(text: String, singleLine: Boolean = false) {
  TextSpace(
    text,
    MaterialTheme.typography.labelMedium,
    Modifier.padding(chipPadding),
    softWrap = !singleLine,
  )
}

/** Takes the space of [text] without a text node, so there is nothing to draw or to read out. */
@Composable
private fun TextSpace(
  text: String,
  style: TextStyle,
  modifier: Modifier = Modifier,
  softWrap: Boolean = true,
) {
  val measurer = rememberTextMeasurer()
  Layout(
    modifier = modifier,
    measurePolicy = { _, constraints ->
      val size = measurer.measure(text, style, softWrap = softWrap, constraints = constraints).size
      layout(size.width, size.height) {}
    },
  )
}

/** "Đã tạm dừng nghe" with the button that does what the notification's "Tiếp tục" does. */
@Composable
private fun PausedBar(onResume: () -> Unit) {
  val colors = LocalDevCaptionColors.current
  Row(
    Modifier.fillMaxWidth()
      .heightIn(min = 48.dp)
      .background(colors.warning, RoundedCornerShape(18.dp))
      .padding(start = 16.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      stringResource(R.string.live_paused),
      modifier =
        Modifier.weight(1f).testTag("live_paused_bar").semantics {
          liveRegion = LiveRegionMode.Polite
        },
      style = MaterialTheme.typography.labelLarge,
      color = colors.onWarning,
    )
    TextButton(
      onResume,
      Modifier.heightIn(min = 48.dp).testTag("live_resume"),
      colors = ButtonDefaults.textButtonColors(contentColor = colors.onWarning),
    ) {
      Text(stringResource(R.string.live_notif_resume), style = MaterialTheme.typography.labelLarge)
    }
  }
}

@Composable
private fun ThinBar(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
  Text(
    text,
    modifier =
      modifier
        .fillMaxWidth()
        .semantics { liveRegion = LiveRegionMode.Polite }
        .background(container, RoundedCornerShape(18.dp))
        .padding(barPadding),
    style = MaterialTheme.typography.labelLarge,
    color = content,
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(modifier: Modifier = Modifier, chips: @Composable () -> Unit) {
  FlowRow(
    modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    chips()
  }
}

@Composable
private fun EngineChip(state: LiveUiState, singleLine: Boolean = false) {
  if (state.showSonioxLabel) {
    SonioxChip(singleLine)
  } else {
    val colors = LocalDevCaptionColors.current
    Chip(
      stringResource(R.string.live_engine_deepgram),
      "live_engine_label",
      colors.containerAlt,
      colors.onContainerAlt,
      singleLine,
    )
  }
}

@Composable
private fun SonioxChip(singleLine: Boolean = false) {
  val colors = LocalDevCaptionColors.current
  Chip(
    stringResource(R.string.live_using_soniox),
    "live_soniox_label",
    colors.warning,
    colors.onWarning,
    singleLine,
  )
}

/** "Đang dùng offline", or the LLM calls left while online. */
@Composable
private fun TranslationChip(
  state: LiveUiState,
  onOffline: () -> Unit,
  singleLine: Boolean = false,
) {
  if (state.showOfflineLabel) {
    OfflineChip(onOffline.takeIf { state.offlineReason != null }, singleLine)
  } else if (state.showRemainingLlm) {
    Chip(
      stringResource(R.string.live_llm_remaining, state.remainingLlmCalls ?: 0),
      "live_llm_remaining",
      MaterialTheme.colorScheme.primaryContainer,
      MaterialTheme.colorScheme.onPrimaryContainer,
      singleLine,
    )
  }
}

/** [onClick] is null when there is no reason to show. */
@Composable
private fun OfflineChip(onClick: (() -> Unit)?, singleLine: Boolean = false) {
  val colors = LocalDevCaptionColors.current
  Chip(
    stringResource(R.string.live_using_offline),
    "live_offline_label",
    colors.warning,
    colors.onWarning,
    singleLine,
    onClick = onClick,
  )
}

@Composable
private fun Chip(
  text: String,
  tag: String,
  container: Color,
  content: Color,
  singleLine: Boolean,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
) {
  Text(
    text,
    modifier =
      modifier
        .testTag(tag)
        // A pill with one line of text, a rounded box with more.
        .clip(RoundedCornerShape(16.dp))
        .background(container)
        // Compose extends the touch area of the chip to 48dp.
        .then(
          if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
          else Modifier
        )
        .padding(chipPadding),
    style = MaterialTheme.typography.labelMedium,
    color = content,
    softWrap = !singleLine,
  )
}

@Composable
private fun offlineText(reason: LiveWarning): String =
  stringResource(
    when (reason) {
      LiveWarning.PerMinuteLimit -> R.string.live_offline_per_minute
      LiveWarning.DailyCap -> R.string.live_offline_daily_cap
      LiveWarning.OfflineOnly -> R.string.live_offline_only
      LiveWarning.NoKey -> R.string.live_offline_no_key
      LiveWarning.InvalidKey -> R.string.live_offline_invalid_key
      LiveWarning.Timeout -> R.string.live_offline_timeout
      LiveWarning.ModelError -> R.string.live_offline_model_error
      LiveWarning.OfflinePackMissing -> R.string.live_offline_pack_missing
    }
  )
