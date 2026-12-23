package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.DarkGradStart
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens

/** Keeps the steps and "Huỷ" on screen below a tall screenshot. */
private val MaxPictureHeight = 320.dp
private const val EMPTY_FRAME_RATIO = 1.5f
private const val WAITING_ALPHA = 0.45f
private const val STREAK_ALPHA = 0.35f

private class StepLook(val label: Int, val icon: Int, val tag: String)

private val StepLooks =
  mapOf(
    ImageStep.Reading to
      StepLook(R.string.image_reading, R.drawable.ic_image, "image_step_reading"),
    ImageStep.Layouting to
      StepLook(R.string.image_layouting, R.drawable.ic_tab_glossary, "image_step_layouting"),
    ImageStep.Translating to
      StepLook(R.string.image_translating, R.drawable.ic_tab_translate, "image_step_translating"),
  )

/** The chosen image with a streak of light over it, the steps of the work and "Huỷ". */
@Composable
internal fun ImageProcessingCard(state: ImageUiState, onCancel: () -> Unit) {
  Column(
    Modifier.fillMaxWidth()
      .background(LocalDevCaptionColors.current.surface, MaterialTheme.shapes.medium)
      .testTag("image_progress")
  ) {
    Picture(state.picture)
    Column(
      Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      state.processingSteps.forEach { step ->
        StepLooks[step]?.let { StepRow(it, reached = step <= state.step) }
      }
    }
    FilledTonalButton(
      onClick = onCancel,
      modifier =
        Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)
          .heightIn(min = 48.dp)
          .testTag("image_cancel"),
    ) {
      Text(stringResource(R.string.image_cancel))
    }
  }
}

@Composable
private fun Picture(picture: ImagePicture?) {
  val ratio = picture?.let { it.width.toFloat() / it.height } ?: EMPTY_FRAME_RATIO
  Box(
    Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier.heightIn(max = MaxPictureHeight)
        .aspectRatio(ratio)
        .clip(RoundedCornerShape(20.dp))
        .background(LocalDevCaptionColors.current.codeBg)
        .testTag("image_picture")
    ) {
      picture?.image?.let {
        Image(
          it,
          contentDescription = null,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.matchParentSize(),
        )
      }
      Streak()
    }
  }
}

/** Same light blue in both colour modes: it lies on the image, not on a themed surface. */
@Composable
private fun BoxScope.Streak() {
  val position by rememberStreakPosition()
  val light = DarkGradStart.copy(alpha = STREAK_ALPHA)
  val clear = light.copy(alpha = 0f)
  Box(
    Modifier.matchParentSize()
      .graphicsLayer { translationX = position * size.width }
      .background(Brush.horizontalGradient(listOf(clear, light, clear)))
      .testTag("image_streak")
  )
}

/**
 * In image widths: -1 is left of the image, 0 covers it (also when animations are off), 1 right.
 */
@Composable
internal fun rememberStreakPosition(): State<Float> =
  if (LocalMotion.current.enabled) {
    rememberInfiniteTransition(label = "streak")
      .animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(tween(MotionTokens.IMAGE_SWEEP_MS, easing = LinearEasing)),
        label = "streak",
      )
  } else {
    remember { mutableFloatStateOf(0f) }
  }

/** A step that is still to come is dimmed, and TalkBack hears it as disabled. */
@Composable
private fun StepRow(look: StepLook, reached: Boolean) {
  val scheme = MaterialTheme.colorScheme
  val stepAlpha by
    animateFloatAsState(
      if (reached) 1f else WAITING_ALPHA,
      LocalMotion.current.enter(MotionTokens.STEP_FADE_MS),
      label = "step",
    )
  Row(
    Modifier.fillMaxWidth()
      .heightIn(min = 44.dp)
      .graphicsLayer { alpha = stepAlpha }
      .semantics(mergeDescendants = true) { if (!reached) disabled() }
      .testTag(look.tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      Modifier.size(28.dp).background(scheme.primaryContainer, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painterResource(look.icon),
        contentDescription = null,
        tint = scheme.onPrimaryContainer,
        modifier = Modifier.size(16.dp),
      )
    }
    Text(
      stringResource(look.label),
      style = MaterialTheme.typography.bodyLarge,
      color = scheme.onSurface,
    )
  }
}
