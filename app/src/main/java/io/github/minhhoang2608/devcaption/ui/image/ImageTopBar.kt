package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import io.github.minhhoang2608.devcaption.ui.translate.DISABLED_ALPHA
import io.github.minhhoang2608.devcaption.ui.translate.SourceChip

/** What an image translation puts in the top bar, which the app shell draws. */
data class ImageTopBar(
  /** Null while the translation is running again. */
  val source: TranslationSource?,
  val direction: Direction,
  val canSwap: Boolean,
  val onSwap: () -> Unit,
)

/** Null until there is a first result: before that there is no direction to swap. */
internal fun ImageUiState.topBar(onSwap: () -> Unit): ImageTopBar? =
  result?.let {
    ImageTopBar(
      source = it.source.takeIf { step == ImageStep.Done },
      direction = direction,
      // After a failed swap the button tries again.
      canSwap = step == ImageStep.Done || step == ImageStep.Failed,
      onSwap = onSwap,
    )
  }

/** Source chip and ⇄ on the right of the top bar (mockup `Image`). */
@Composable
internal fun ImageTopBarActions(bar: ImageTopBar) {
  val haptics = LocalHapticFeedback.current
  val rotation by
    animateFloatAsState(
      if (bar.direction == Direction.EN_VI) 0f else 180f,
      LocalMotion.current.move(MotionTokens.SWAP_MS),
      label = "swap",
    )
  if (bar.source != null && sourceFitsTopBar()) {
    SourceChip(bar.source, Modifier.padding(end = 10.dp), "image_source")
  }
  IconButton(
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      bar.onSwap()
    },
    modifier = Modifier.size(48.dp).testTag("image_swap"),
    enabled = bar.canSwap,
  ) {
    Icon(
      painterResource(R.drawable.ic_swap),
      stringResource(R.string.translate_swap),
      Modifier.alpha(if (bar.canSwap) 1f else DISABLED_ALPHA).graphicsLayer {
        rotationZ = rotation
      },
      tint = MaterialTheme.colorScheme.primary,
    )
  }
}

/** When false, the chip moves from the top bar to the top of the result, so it is never cut. */
@Composable
internal fun sourceFitsTopBar(): Boolean =
  sourceFitsTopBar(LocalConfiguration.current.screenWidthDp, LocalDensity.current.fontScale)

/** 144dp for the buttons and paddings, 205dp for the title and the chip at the normal font size. */
internal fun sourceFitsTopBar(widthDp: Int, fontScale: Float): Boolean =
  widthDp >= 144 + 205 * fontScale
