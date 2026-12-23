package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens

/**
 * Scale of an icon that bounces once each time [count] goes up. Read it in `graphicsLayer`, so the
 * bounce only redraws.
 */
@Composable
internal fun rememberPopScale(count: Int): () -> Float {
  val motion = LocalMotion.current
  val scale = remember { Animatable(1f) }
  LaunchedEffect(count) {
    if (count == 0 || !motion.enabled) return@LaunchedEffect
    scale.snapTo(MotionTokens.POP_START_SCALE)
    scale.animateTo(1f, motion.pop())
  }
  return { scale.value }
}
