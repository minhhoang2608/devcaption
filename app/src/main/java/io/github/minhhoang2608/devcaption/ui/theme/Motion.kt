package io.github.minhhoang2608.devcaption.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Durations, distances and easings of docs/design/README.md § Chuyển động. */
object MotionTokens {
  /** The pill behind the selected tab or segment slides to the new one. */
  const val SELECT_MS = 260

  /** The content of a tab fades. */
  const val CONTENT_FADE_MS = 160
  const val SUB_SCREEN_OPEN_MS = 240
  const val SUB_SCREEN_BACK_MS = 180

  /** The result card rises and fades in. */
  const val RESULT_MS = 240

  /** One pass of the light over the loading bars. */
  const val LOADING_SWEEP_MS = 1100

  /** The direction arrow makes a half-turn. */
  const val SWAP_MS = 260

  /** The copy and favourite icons bounce once: from small, over the full size, back to it. */
  const val POP_MS = 280
  const val POP_START_SCALE = 0.6f
  const val POP_PEAK_SCALE = 1.18f
  const val POP_PEAK_MS = 168

  /** How far a sub-screen slides in from the right. */
  val SubScreenSlide = 28.dp

  /** How far the result card rises. */
  val ResultRise = 14.dp

  /** Something appears. */
  val EnterEasing: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

  /** Something moves from one place to another. */
  val MoveEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/**
 * Builds the animation specs of the app. When [enabled] is false every spec jumps to the final
 * state. Durations are not multiplied by the system scale here: Compose already does that.
 */
@Immutable
data class Motion(val enabled: Boolean = true) {
  fun <T> enter(durationMs: Int): FiniteAnimationSpec<T> =
    spec(durationMs, MotionTokens.EnterEasing)

  fun <T> move(durationMs: Int): FiniteAnimationSpec<T> = spec(durationMs, MotionTokens.MoveEasing)

  /** A single bounce that ends at the full size. */
  fun pop(): FiniteAnimationSpec<Float> =
    if (enabled)
      keyframes<Float> {
        durationMillis = MotionTokens.POP_MS
        MotionTokens.POP_PEAK_SCALE at MotionTokens.POP_PEAK_MS
      }
    else snap()

  private fun <T> spec(durationMs: Int, easing: Easing): FiniteAnimationSpec<T> =
    if (enabled) tween(durationMs, easing = easing) else snap()
}

/** Android's "remove animations" sets the animator duration scale to 0. */
fun motionFor(animatorDurationScale: Float) = Motion(enabled = animatorDurationScale > 0f)

val LocalMotion = staticCompositionLocalOf { Motion() }

/** The [Motion] of the current system setting; follows a change while the app is open. */
@Composable
internal fun rememberSystemMotion(): Motion {
  val context = LocalContext.current.applicationContext
  var scale by remember(context) { mutableFloatStateOf(animatorDurationScale(context)) }
  DisposableEffect(context) {
    val observer =
      object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
          scale = animatorDurationScale(context)
        }
      }
    context.contentResolver.registerContentObserver(
      Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
      false,
      observer,
    )
    onDispose { context.contentResolver.unregisterContentObserver(observer) }
  }
  return motionFor(scale)
}

private fun animatorDurationScale(context: Context): Float =
  Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
