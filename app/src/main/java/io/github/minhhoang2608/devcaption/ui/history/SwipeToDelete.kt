package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens
import kotlin.math.abs
import kotlin.math.sign

/** Faster than this (per second) deletes even when the row moved less than half its width. */
private val FlingSpeed = 250.dp

/**
 * Calls [onDelete] when [content] is swiped away to the left or the right; a shorter swipe goes
 * back.
 *
 * Not Material's SwipeToDismissBox: its state is saved under the key of the list item, so a
 * restored row would come back swiped away.
 */
@Composable
internal fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
  var offset by remember { mutableFloatStateOf(0f) }
  var width by remember { mutableIntStateOf(0) }
  val currentOnDelete by rememberUpdatedState(onDelete)
  val motion = LocalMotion.current
  val flingSpeed = with(LocalDensity.current) { FlingSpeed.toPx() }
  val dragState = rememberDraggableState { offset += it }
  Box(
    Modifier.onSizeChanged { width = it.width }
      .draggable(
        dragState,
        Orientation.Horizontal,
        onDragStopped = { velocity ->
          val fling = abs(velocity) > flingSpeed
          val delete =
            if (fling) sign(velocity) == sign(offset) else width > 0 && abs(offset) > width / 2f
          val target = if (delete) sign(offset) * width else 0f
          // Inside drag, so dragging the row again stops the animation (and the delete).
          dragState.drag {
            animate(offset, target, animationSpec = motion.enter(MotionTokens.SWIPE_SETTLE_MS)) {
              value,
              _ ->
              dragBy(value - offset)
            }
          }
          if (delete) currentOnDelete()
        },
      )
      .graphicsLayer {
        translationX = offset
        alpha = if (width == 0) 1f else 1f - (abs(offset) / width).coerceAtMost(1f)
      }
  ) {
    content()
  }
}
