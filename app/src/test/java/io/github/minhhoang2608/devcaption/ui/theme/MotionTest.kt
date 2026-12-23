package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MotionTest {
  private class SystemScale : MotionDurationScale {
    override var scaleFactor by mutableFloatStateOf(0f)
  }

  private val system = SystemScale()

  @OptIn(ExperimentalTestApi::class) @get:Rule val rule = createComposeRule(effectContext = system)

  @Test
  fun tokens_matchTheDesignTable() {
    assertEquals(260, MotionTokens.SELECT_MS)
    assertEquals(160, MotionTokens.CONTENT_FADE_MS)
    assertEquals(240, MotionTokens.SUB_SCREEN_OPEN_MS)
    assertEquals(180, MotionTokens.SUB_SCREEN_BACK_MS)
    assertEquals(280, MotionTokens.POP_MS)
    assertEquals(200, MotionTokens.STEP_FADE_MS)
    assertEquals(1200, MotionTokens.IMAGE_SWEEP_MS)
    assertEquals(28f, MotionTokens.SubScreenSlide.value)
    assertEquals(240, MotionTokens.RESULT_MS)
    assertEquals(220, MotionTokens.CAPTION_MS)
    assertEquals(14f, MotionTokens.ResultRise.value)
    assertEquals(1100, MotionTokens.LOADING_SWEEP_MS)
    assertEquals(260, MotionTokens.SWAP_MS)
    assertEquals(200, MotionTokens.LISTENING_BAR_MS)
    assertEquals(14f, MotionTokens.ListeningBarRise.value)
  }

  @Test
  fun normalScale_usesTheDurationAndEasing() {
    listOf(0.5f, 1f, 10f).forEach { scale ->
      val motion = motionFor(scale)
      val enter = motion.enter<Float>(240) as TweenSpec
      val move = motion.move<Float>(260) as TweenSpec
      // Not multiplied by the scale: Compose does that on its own.
      assertEquals(240, enter.durationMillis)
      assertEquals(MotionTokens.EnterEasing, enter.easing)
      assertEquals(260, move.durationMillis)
      assertEquals(MotionTokens.MoveEasing, move.easing)
    }
  }

  @Test
  fun scaleZero_jumpsToTheFinalState() {
    val motion = motionFor(0f)
    assertFalse(motion.enabled)
    assertTrue(motion.enter<Float>(240) is SnapSpec)
    assertTrue(motion.move<Float>(260) is SnapSpec)
    assertTrue(motion.pop() is SnapSpec)
  }

  @Test
  fun theme_providesTheSystemSetting_andFollowsAChange() {
    var motion: Motion? = null
    rule.setContent { DevCaptionTheme { motion = LocalMotion.current } }
    rule.waitForIdle()
    assertEquals(Motion(enabled = false), motion)
    rule.runOnIdle { system.scaleFactor = 1f }
    rule.waitForIdle()
    assertEquals(Motion(enabled = true), motion)
  }
}
