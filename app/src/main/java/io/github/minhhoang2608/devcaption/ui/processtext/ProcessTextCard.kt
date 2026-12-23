package io.github.minhhoang2608.devcaption.ui.processtext

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.components.rememberPopScale
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.devCaptionBackground
import io.github.minhhoang2608.devcaption.ui.translate.COPIED_LABEL_MS
import io.github.minhhoang2608.devcaption.ui.translate.LoadingCard
import io.github.minhhoang2608.devcaption.ui.translate.SourceChip
import io.github.minhhoang2608.devcaption.ui.translate.WarningLine
import io.github.minhhoang2608.devcaption.ui.translate.withInlineCode
import kotlinx.coroutines.delay

/**
 * The bottom panel over another app (mockup `ProcessText`). Only the translation scrolls, so the
 * header and the buttons stay visible when [modifier] limits the height.
 */
@Composable
fun ProcessTextCard(
  state: ProcessTextUiState,
  onCopy: () -> Unit,
  onOpenInApp: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier
      .fillMaxWidth()
      .testTag("processtext_card")
      .clip(RoundedCornerShape(28.dp))
      .devCaptionBackground()
      .padding(8.dp)
  ) {
    Header(state.result?.source, onClose)
    state.result?.warning?.let {
      Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) { WarningLine(it) }
    }
    Box(Modifier.weight(1f, fill = false)) {
      if (state.loading) Box(Modifier.testTag("processtext_loading")) { LoadingCard() }
      else Body(state)
    }
    Row(
      Modifier.padding(top = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      state.result?.let { CopyButton(it.text, onCopy, Modifier.weight(1f)) }
      OpenInAppButton(onOpenInApp, Modifier.weight(1f))
    }
  }
}

@Composable
private fun Header(source: TranslationSource?, onClose: () -> Unit) {
  Row(
    Modifier.padding(start = 12.dp, top = 4.dp, end = 4.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Its own row, so a large font never takes space from the close button.
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
      Text(
        stringResource(R.string.app_name),
        Modifier.weight(1f).testTag("processtext_title"),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      source?.let { SourceChip(it, tag = "processtext_source") }
    }
    IconButton(onClick = onClose, modifier = Modifier.testTag("processtext_close")) {
      Icon(
        painterResource(R.drawable.ic_close),
        stringResource(R.string.processtext_close),
        tint = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun Body(state: ProcessTextUiState) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  Box(
    Modifier.fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .background(colors.surface)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 18.dp, vertical = 16.dp)
  ) {
    if (state.error != null) {
      Text(
        stringResource(state.error.message),
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.error,
        modifier = Modifier.testTag("processtext_error"),
      )
    } else {
      val text = state.result?.text.orEmpty()
      val code = remember(text) { ProtectedSegments.protectedRanges(text) }
      Text(
        withInlineCode(text, colors, code, scheme.onSurface, codeSize = 0.88.em),
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 17.sp, lineHeight = 25.5.sp),
        color = scheme.onSurface,
        modifier = Modifier.testTag("processtext_result"),
      )
    }
  }
}

/** "Sao chép", then "Đã sao chép" for a moment, like on Dịch. */
@Composable
private fun CopyButton(text: String, onCopy: () -> Unit, modifier: Modifier) {
  val haptics = LocalHapticFeedback.current
  var copies by remember(text) { mutableIntStateOf(0) }
  var copied by remember(text) { mutableStateOf(false) }
  LaunchedEffect(text, copies) {
    if (copied) {
      delay(COPIED_LABEL_MS)
      copied = false
    }
  }
  val scale = rememberPopScale(copies)
  GradientPillButton(
    stringResource(if (copied) R.string.translate_copied else R.string.translate_copy),
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      copied = true
      copies++
      onCopy()
    },
    modifier = modifier.testTag("processtext_copy"),
    icon = R.drawable.ic_copy,
    iconModifier =
      Modifier.graphicsLayer {
        scaleX = scale()
        scaleY = scale()
      },
  )
}

@Composable
private fun OpenInAppButton(onClick: () -> Unit, modifier: Modifier) {
  Box(
    modifier
      .testTag("processtext_open")
      .heightIn(min = 48.dp)
      .clip(PillShape)
      .background(LocalDevCaptionColors.current.surface)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      stringResource(R.string.processtext_open_in_app),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
  }
}
