package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens

/** Three bars in place of the result while it is on its way (mockup `TranslateLoading`). */
@Composable
internal fun LoadingCard() {
  val label = stringResource(R.string.image_translating)
  val sweep by rememberLoadingSweepPosition()
  val bar = MaterialTheme.colorScheme.primaryContainer
  val light = LocalDevCaptionColors.current.surface
  Column(
    Modifier.fillMaxWidth()
      .background(light, RoundedCornerShape(24.dp))
      .testTag("translate_loading")
      .semantics { contentDescription = label }
      .padding(horizontal = 18.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    listOf(0.92f, 1f, 0.64f).forEach { fraction ->
      Box(
        Modifier.fillMaxWidth(fraction)
          .height(14.dp)
          .testTag("translate_loading_bar")
          .clip(RoundedCornerShape(7.dp))
          .drawBehind {
            drawRect(bar)
            val left = sweep * size.width
            val clear = light.copy(alpha = 0f)
            drawRect(
              Brush.horizontalGradient(
                listOf(clear, light, clear),
                startX = left,
                endX = left + size.width,
              ),
              topLeft = Offset(left, 0f),
              size = size,
            )
          }
      )
    }
  }
}

/**
 * In bar widths: -1 is left of the bar, 0 covers it, 1 right. With animations off it stays at -1,
 * so the bars are plain.
 */
@Composable
internal fun rememberLoadingSweepPosition(): State<Float> =
  if (LocalMotion.current.enabled) {
    rememberInfiniteTransition(label = "loading")
      .animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(tween(MotionTokens.LOADING_SWEEP_MS, easing = LinearEasing)),
        label = "sweep",
      )
  } else {
    remember { mutableFloatStateOf(-1f) }
  }
