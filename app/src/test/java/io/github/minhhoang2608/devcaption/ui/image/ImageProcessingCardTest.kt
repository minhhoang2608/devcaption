package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.Motion
import io.github.minhhoang2608.devcaption.ui.theme.motionFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageProcessingCardTest {
  @get:Rule val rule = createComposeRule()

  private val state = mutableStateOf(ImageUiState(usesAiLayout = true))
  private var cancelled = 0

  private fun show(fontScale: Float = 1f) =
    rule.setContent {
      DevCaptionTheme {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
          Column(Modifier.verticalScroll(rememberScrollState())) {
            ImageProcessingCard(state.value) { cancelled++ }
          }
        }
      }
    }

  private fun step(name: String) = rule.onNodeWithTag("image_step_$name")

  @Test
  fun stepsNotReachedYet_areDimmed() {
    show()
    step("reading").assertTextEquals("Đang đọc chữ…").assertIsEnabled()
    step("layouting").assertTextEquals("Đang dựng bố cục…").assertIsNotEnabled()
    step("translating").assertTextEquals("Đang dịch…").assertIsNotEnabled()

    state.value = state.value.copy(step = ImageStep.Layouting)
    step("reading").assertIsEnabled()
    step("layouting").assertIsEnabled()
    step("translating").assertIsNotEnabled()

    state.value = state.value.copy(step = ImageStep.Translating)
    step("reading").assertIsEnabled()
    step("layouting").assertIsEnabled()
    step("translating").assertIsEnabled()
  }

  @Test
  fun withoutAiLayout_thatStepIsAbsent() {
    state.value = ImageUiState(usesAiLayout = false)
    show()
    listOf(ImageStep.Reading, ImageStep.Translating).forEach {
      state.value = state.value.copy(step = it)
      step("reading").assertIsDisplayed()
      step("translating").assertIsDisplayed()
      rule.onAllNodesWithText("Đang dựng bố cục…").assertCountEquals(0)
    }
  }

  @Test
  fun cancel_callsBack_andIsReachableWithATallPictureAndABigFont() {
    state.value = state.value.copy(picture = ImagePicture(null, 1080, 4000))
    show(fontScale = 2f)
    rule
      .onNodeWithTag("image_cancel")
      .performScrollTo()
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertEquals(1, cancelled)
  }

  @Test
  fun picture_keepsItsShape_andATallOneIsLimited() {
    fun size() = rule.onNodeWithTag("image_picture").fetchSemanticsNode().size
    state.value = state.value.copy(picture = ImagePicture(null, 1200, 600))
    show()
    val wide = size()
    assertEquals(2f, wide.width.toFloat() / wide.height, 0.05f)
    state.value = state.value.copy(picture = ImagePicture(null, 1000, 2000))
    rule.waitForIdle()
    val tall = size()
    assertEquals(320, tall.height)
    assertEquals(160, tall.width)
  }

  @Test
  fun streak_coversThePictureWhileProcessing_andGoesAwayWithTheResult() {
    val screen = mutableStateOf(ImageUiState())
    val snackbar = SnackbarHostState()
    rule.setContent {
      DevCaptionTheme {
        ImageScreen(
          state = screen.value,
          snackbarHostState = snackbar,
          onCancel = {},
          onSwap = {},
          onCopy = {},
          onPickAnother = {},
        )
      }
    }
    listOf(ImageStep.Reading, ImageStep.Layouting, ImageStep.Translating).forEach {
      screen.value = ImageUiState(step = it)
      rule.onAllNodesWithTag("image_streak").assertCountEquals(1)
    }
    listOf(ImageStep.Done, ImageStep.NoText, ImageStep.OpenFailed, ImageStep.Failed).forEach {
      screen.value = ImageUiState(step = it)
      rule.onAllNodesWithTag("image_streak").assertCountEquals(0)
    }
  }

  private fun streakPosition(motion: Motion = Motion()): State<Float> {
    lateinit var position: State<Float>
    rule.mainClock.autoAdvance = false
    rule.setContent {
      CompositionLocalProvider(LocalMotion provides motion) { position = rememberStreakPosition() }
    }
    rule.mainClock.advanceTimeBy(96)
    return position
  }

  @Test
  fun streak_crossesInOnePointTwoSeconds_andRepeats() {
    val position = streakPosition()
    val start = position.value
    assertTrue("start: $start", start in -1f..-0.7f)
    rule.mainClock.advanceTimeBy(304)
    assertEquals(start + 2f * 304 / 1200, position.value, 0.05f)
    rule.mainClock.advanceTimeBy(896)
    assertEquals(start, position.value, 0.05f)
  }

  @Test
  fun streak_isStillWhenTheSystemTurnsAnimationsOff() {
    // MotionTest proves that a system scale of 0 gives this Motion.
    val position = streakPosition(motionFor(0f))
    assertEquals(0f, position.value, 0f)
    rule.mainClock.advanceTimeBy(304)
    assertEquals(0f, position.value, 0f)
  }
}
