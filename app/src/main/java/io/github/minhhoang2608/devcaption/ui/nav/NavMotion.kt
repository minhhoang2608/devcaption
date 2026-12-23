package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import io.github.minhhoang2608.devcaption.ui.theme.Motion
import io.github.minhhoang2608.devcaption.ui.theme.MotionTokens

/** How the content changes between two destinations (design README § Chuyển động). */
enum class NavMove(val durationMs: Int) {
  TabSwitch(MotionTokens.CONTENT_FADE_MS),
  OpenSubScreen(MotionTokens.SUB_SCREEN_OPEN_MS),
  Back(MotionTokens.SUB_SCREEN_BACK_MS),
}

/** Between two tabs it is always a tab switch, also when NavHost reports the change as a pop. */
fun navMove(fromRoute: String?, toRoute: String?, pop: Boolean): NavMove =
  when {
    shellChrome(fromRoute).isTab && shellChrome(toRoute).isTab -> NavMove.TabSwitch
    pop -> NavMove.Back
    else -> NavMove.OpenSubScreen
  }

/** The new screen: a sub-screen slides in from the right, everything else only fades in. */
fun navEnter(move: NavMove, motion: Motion, slidePx: Int): EnterTransition {
  if (!motion.enabled) return EnterTransition.None
  val fade = fadeIn(motion.enter(move.durationMs))
  return if (move == NavMove.OpenSubScreen)
    fade + slideInHorizontally(motion.move(move.durationMs)) { slidePx }
  else fade
}

/** The old screen: a closed sub-screen slides back to the right, everything else only fades out. */
fun navExit(move: NavMove, motion: Motion, slidePx: Int): ExitTransition {
  if (!motion.enabled) return ExitTransition.None
  val fade = fadeOut(motion.enter(move.durationMs))
  return if (move == NavMove.Back)
    fade + slideOutHorizontally(motion.move(move.durationMs)) { slidePx }
  else fade
}
