package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.ui.components.IconPillButton
import io.github.minhhoang2608.devcaption.ui.components.Segment
import io.github.minhhoang2608.devcaption.ui.components.SegmentedSelector
import io.github.minhhoang2608.devcaption.ui.components.rememberPopScale
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.translate.SourceChip

/**
 * The two views of the result and its actions (mockups `Image`, `ImageArticle`, `ImageOverlay`).
 */
@Composable
internal fun ImageResult(
  state: ImageUiState,
  result: ImageTranslation,
  onViewChange: (ImageView) -> Unit,
  onPieceTap: (Int) -> Unit,
  onCopy: () -> Unit,
  onPickAnother: () -> Unit,
) {
  if (!sourceFitsTopBar()) SourceChip(result.source, tag = "image_source")
  SegmentedSelector(
    label = stringResource(R.string.image_view_label),
    segments =
      listOf(
        Segment(ImageView.Layout, stringResource(R.string.image_view_layout), "image_view_layout"),
        Segment(
          ImageView.Overlay,
          stringResource(R.string.image_view_overlay),
          "image_view_overlay",
        ),
      ),
    selected = state.view,
    onSelect = onViewChange,
    containerColor = LocalDevCaptionColors.current.surface,
  )
  if (state.view == ImageView.Layout && result.layoutKind == LayoutKind.SIMPLE) SimpleLayoutChip()
  val fade = rememberFadeIn(state.view)
  Box(
    Modifier.fillMaxWidth()
      .graphicsLayer { alpha = fade() }
      .background(LocalDevCaptionColors.current.surface, MaterialTheme.shapes.medium)
      .testTag("image_result_card")
  ) {
    when (state.view) {
      ImageView.Layout ->
        Column(
          Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          LayoutBlocks(result.blocks)
        }
      ImageView.Overlay -> OverlayCard(state, onPieceTap)
    }
  }
  Actions(onCopy, onPickAnother)
}

@Composable
private fun SimpleLayoutChip() {
  val colors = LocalDevCaptionColors.current
  Text(
    stringResource(R.string.image_simple_layout),
    style = MaterialTheme.typography.labelMedium,
    color = colors.onWarning,
    modifier =
      Modifier.background(colors.warning, PillShape)
        .padding(horizontal = 11.dp, vertical = 4.dp)
        .testTag("image_layout_label"),
  )
}

@Composable
private fun OverlayCard(state: ImageUiState, onPieceTap: (Int) -> Unit) {
  Column(Modifier.fillMaxWidth()) {
    val overlay = state.overlay
    if (overlay == null) {
      Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(32.dp).testTag("image_overlay_progress"))
      }
    } else {
      ImageOverlayView(
        overlay,
        state.selectedPiece,
        onPieceTap,
        Modifier.padding(12.dp).clip(RoundedCornerShape(20.dp)),
      )
    }
    Text(
      stringResource(R.string.image_overlay_hint),
      Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp).testTag("image_overlay_hint"),
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun Actions(onCopy: () -> Unit, onPickAnother: () -> Unit) {
  val haptics = LocalHapticFeedback.current
  var copies by remember { mutableIntStateOf(0) }
  // Equal heights, also when a large font wraps one label.
  Row(
    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    IconPillButton(
      stringResource(R.string.translate_copy),
      R.drawable.ic_copy,
      onClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        copies++
        onCopy()
      },
      modifier = Modifier.weight(1f).fillMaxHeight().testTag("image_copy"),
      iconScale = rememberPopScale(copies),
    )
    IconPillButton(
      stringResource(R.string.image_other),
      R.drawable.ic_image,
      onClick = onPickAnother,
      modifier = Modifier.weight(1f).fillMaxHeight().testTag("image_other"),
      container = LocalDevCaptionColors.current.surface,
      content = MaterialTheme.colorScheme.onSurface,
    )
  }
}

/** 0 → 1 each time [view] changes. */
@Composable
private fun rememberFadeIn(view: ImageView): () -> Float {
  val motion = LocalMotion.current
  val alpha = remember(view) { Animatable(if (motion.enabled) 0f else 1f) }
  LaunchedEffect(alpha) { alpha.animateTo(1f, motion.enter(MotionTokens.CONTENT_FADE_MS)) }
  return { alpha.value }
}
