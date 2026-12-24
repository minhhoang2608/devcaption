package io.github.minhhoang2608.devcaption.ui.translate

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens

/** Direction, text, the three ways to fill it and "Dịch" in one card (mockup `TranslateEmpty`). */
@Composable
internal fun TranslateInputCard(
  state: TranslateUiState,
  onInputChange: (String) -> Unit,
  onTranslate: () -> Unit,
  onSwap: () -> Unit,
  onClear: () -> Unit,
  onPaste: () -> Unit,
  onTakePhoto: () -> Unit,
  onPickImage: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val focusManager = LocalFocusManager.current
  val keyboard = LocalSoftwareKeyboardController.current
  Column(
    Modifier.fillMaxWidth()
      .background(LocalDevCaptionColors.current.surface, RoundedCornerShape(24.dp))
      .testTag("translate_input_card")
  ) {
    DirectionRow(state.direction, showClear = state.input.isNotEmpty(), onSwap, onClear)
    InputField(state.input, onInputChange)
    Row(
      Modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      CardIcon(R.drawable.ic_paste, R.string.translate_paste, "translate_paste", primary, onPaste)
      CardIcon(
        R.drawable.ic_camera,
        R.string.translate_take_photo,
        "translate_take_photo",
        primary,
        onTakePhoto,
      )
      CardIcon(
        R.drawable.ic_image,
        R.string.translate_pick_image,
        "translate_pick_image",
        primary,
        onPickImage,
      )
      Spacer(Modifier.weight(1f))
      // Keeps its full colour while a translation runs, as in the mockup.
      GradientPillButton(
        stringResource(R.string.translate_button),
        {
          keyboard?.hide()
          focusManager.clearFocus()
          onTranslate()
        },
        Modifier.testTag("translate_button"),
        enabled = state.canTranslate,
        dimmed = state.input.isBlank(),
      )
    }
  }
}

@Composable
private fun DirectionRow(
  direction: Direction,
  showClear: Boolean,
  onSwap: () -> Unit,
  onClear: () -> Unit,
) {
  val en = stringResource(R.string.lang_en)
  val vi = stringResource(R.string.lang_vi)
  val (from, to) = if (direction == Direction.EN_VI) en to vi else vi to en
  val style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurface)
  val haptics = LocalHapticFeedback.current
  val rotation by
    animateFloatAsState(
      if (direction == Direction.EN_VI) 0f else 180f,
      LocalMotion.current.move(MotionTokens.SWAP_MS),
      label = "swap",
    )
  Row(
    Modifier.fillMaxWidth().padding(start = 18.dp, top = 4.dp, end = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
      Text(from, Modifier.weight(1f, fill = false).testTag("translate_from"), style = style)
      CardIcon(
        R.drawable.ic_swap,
        R.string.translate_swap,
        "translate_swap",
        MaterialTheme.colorScheme.primary,
        onClick = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSwap()
        },
        iconModifier = Modifier.graphicsLayer { rotationZ = rotation },
      )
      Text(to, Modifier.weight(1f, fill = false).testTag("translate_to"), style = style)
    }
    if (showClear) {
      CardIcon(
        R.drawable.ic_close,
        R.string.translate_clear,
        "translate_clear",
        MaterialTheme.colorScheme.onSurfaceVariant,
        onClear,
        size = 20.dp,
      )
    }
  }
}

@Composable
private fun InputField(input: String, onInputChange: (String) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp, lineHeight = 23.sp)
  BasicTextField(
    value = input,
    onValueChange = onInputChange,
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = if (input.isEmpty()) 150.dp else 92.dp)
        .testTag("translate_input"),
    textStyle = style.copy(color = scheme.onSurface),
    cursorBrush = SolidColor(scheme.primary),
  ) { field ->
    Box(Modifier.padding(start = 18.dp, top = 2.dp, end = 18.dp, bottom = 10.dp)) {
      if (input.isEmpty()) {
        Text(
          stringResource(R.string.translate_hint),
          style = style,
          color = scheme.onSurfaceVariant,
        )
      }
      field()
    }
  }
}

/** A 48dp icon button named for TalkBack. */
@Composable
internal fun CardIcon(
  @DrawableRes icon: Int,
  @StringRes label: Int,
  tag: String,
  tint: Color,
  onClick: () -> Unit,
  iconModifier: Modifier = Modifier,
  size: Dp = 24.dp,
) {
  IconButton(onClick, Modifier.size(48.dp).testTag(tag)) {
    Icon(painterResource(icon), stringResource(label), iconModifier.size(size), tint)
  }
}
