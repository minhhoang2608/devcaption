package io.github.minhhoang2608.devcaption.ui.live

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.Motion
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The layout of mockup Live: top row, control bar and the ring around the stop button. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
class LiveRunningScreenTest {
  @get:Rule val rule = createComposeRule()

  private val listening =
    LiveUiState(ListenState.Listening, elapsedSeconds = 42 * 60 + 10, remainingLlmCalls = 961)
  private var state by mutableStateOf(listening)
  private var level by mutableFloatStateOf(0f)
  private var stops = 0
  private var minimised = 0
  private var resumes = 0

  /** The density is 1, so pixels are dp. */
  private fun show(dark: Boolean = false, fontScale: Float = 1f, motion: Motion = Motion()) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          CompositionLocalProvider(LocalMotion provides motion) {
            LiveScreen(
              state,
              onStartStop = { stops++ },
              onOpenSettings = {},
              onOpenSystemSettings = {},
              audioLevel = { level },
              onMinimise = { minimised++ },
              onResume = { resumes++ },
            )
          }
        }
      }
    }

  private fun scale(): Float {
    val ring = rule.onNodeWithTag("live_level").fetchSemanticsNode()
    return ring.boundsInRoot.width / ring.size.width
  }

  private fun bounds(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

  @Test
  fun topRow_showsTimerSourceAndCallsLeft_inOneRow() {
    show()
    rule.onNodeWithTag("live_timer").assertIsDisplayed().assertTextEquals("42:10")
    rule.onNodeWithTag("live_engine_label").assertIsDisplayed().assertTextEquals("Deepgram")
    rule.onNodeWithTag("live_llm_remaining").assertIsDisplayed().assertTextEquals("LLM còn 961")
    assertTrue(bounds("live_timer").right <= bounds("live_engine_label").left)
    assertTrue(bounds("live_engine_label").right <= bounds("live_llm_remaining").left)
    assertEquals(bounds("live_engine_label").top, bounds("live_llm_remaining").top)
    assertTrue(bounds("live_llm_remaining").bottom <= bounds("live_captions_slot").top)
  }

  @Test
  fun minimiseButton_isLeftOfTheTimer_withNameAndLargeTarget() {
    show()
    rule
      .onNodeWithTag("live_minimise")
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
      .assertContentDescriptionEquals("Thu nhỏ, vẫn nghe tiếp")
      .assertWidthIsAtLeast(48.dp)
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertEquals(1, minimised)
    assertTrue(bounds("live_minimise").right <= bounds("live_timer").left)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun longChips_wrapInsideTheScreen() {
    state =
      listening.copy(
        activeEngine = ActiveSpeechEngine.SONIOX,
        usingOffline = true,
        offlineReason = LiveWarning.InvalidKey,
      )
    show()
    listOf("live_soniox_label", "live_offline_label").forEach {
      rule.onNodeWithTag(it).assertIsDisplayed()
      assertTrue(it, bounds(it).left >= bounds("live_timer").right)
      assertTrue(it, bounds(it).right <= 360.dp)
    }
    assertTrue(bounds("live_soniox_label").bottom <= bounds("live_offline_label").top)
    assertTrue(bounds("live_offline_label").bottom <= bounds("live_captions_slot").top)
  }

  @Test
  fun reconnectBar_isUnderTheTopRow() {
    state = listening.copy(reconnecting = true)
    show()
    assertTrue(bounds("live_timer").bottom <= bounds("live_reconnect_bar").top)
    assertTrue(bounds("live_reconnect_bar").bottom <= bounds("live_captions_slot").top)
  }

  @Test
  fun controlBar_hasThreeButtons_withNamesAndLargeTargets() {
    show()
    val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    rule
      .onNodeWithTag("live_text_size")
      .assert(button)
      .assertHasClickAction()
      .assertTextEquals("Cỡ chữ")
      .assertWidthIsEqualTo(104.dp)
      .assertHeightIsAtLeast(64.dp)
    rule
      .onNodeWithTag("live_start_stop")
      .assert(button)
      .assertHasClickAction()
      .assertContentDescriptionEquals("Dừng nghe")
      .assertWidthIsEqualTo(64.dp)
      .assertHeightIsEqualTo(64.dp)
      .performClick()
    rule
      .onNodeWithTag("live_self_speaking")
      .assert(button)
      .assertTextEquals("Tôi đang nói")
      .assertWidthIsAtLeast(48.dp)
      .assertHeightIsAtLeast(64.dp)
    assertEquals(1, stops)
    rule.onNodeWithTag("live_text_size").performClick()
    rule.onNodeWithTag("live_text_size_sheet").assertIsDisplayed()
  }

  @Test
  fun stopButton_staysInTheMiddle_alsoWhenPaused() {
    show()
    fun middle() = bounds("live_start_stop").let { (it.left + it.right).value / 2 }
    assertEquals(180f, middle(), 0.6f)
    state = listening.copy(listen = ListenState.Paused)
    rule.onNodeWithTag("live_self_speaking").assertIsNotEnabled()
    assertEquals(180f, middle(), 0.6f)
  }

  @Test
  fun held_saysDangGiu_withTheStatusAboveTheBar() {
    state = listening.copy(selfSpeaking = true)
    show()
    rule.onNodeWithTag("live_self_speaking").assertTextEquals("Đang giữ")
    rule
      .onNodeWithTag("live_self_speaking_status")
      .assertIsDisplayed()
      .assertTextEquals("Đang tạm ngừng nghe, thả nút để tiếp tục")
    assertTrue(bounds("live_self_speaking_status").bottom <= bounds("live_control_bar").top)
  }

  @Test
  fun ringScale_isOnePlus28PercentOfTheLevel() {
    assertEquals(1f, ringScale(0f), 0f)
    assertEquals(1.14f, ringScale(0.5f), 0.0001f)
    assertEquals(1.28f, ringScale(1f), 0.0001f)
    assertEquals(1f, ringScale(-1f), 0f)
    assertEquals(1.28f, ringScale(2f), 0.0001f)
  }

  @Test
  fun ring_followsTheLevel_andRestsInSilenceOrWhileHeld() {
    show()
    assertEquals(1f, scale(), 0.001f)
    listOf(0.25f, 1f, 0.5f).forEach {
      level = it
      rule.waitForIdle()
      assertEquals("level $it", 1f + 0.28f * it, scale(), 0.005f)
    }
    state = listening.copy(selfSpeaking = true)
    rule.waitForIdle()
    assertEquals(1f, scale(), 0.001f)
    level = 0.9f
    rule.waitForIdle()
    assertEquals(1f, scale(), 0.001f)
    state = listening
    rule.waitForIdle()
    assertEquals(1.252f, scale(), 0.005f)
    level = 0f
    rule.waitForIdle()
    assertEquals(1f, scale(), 0.001f)
  }

  /** The scale a few frames after the level went from 0 to 1. */
  private fun scaleSoonAfterALoudLevel(motion: Motion): Float {
    show(motion = motion)
    rule.waitForIdle()
    rule.mainClock.autoAdvance = false
    level = 1f
    rule.waitForIdle()
    repeat(4) { rule.mainClock.advanceTimeByFrame() }
    return scale()
  }

  @Test
  fun ring_movesSmoothly_withAnimationsOn() {
    assertTrue(scaleSoonAfterALoudLevel(Motion(enabled = true)) < 1.275f)
    rule.mainClock.advanceTimeBy(300)
    assertEquals(1.28f, scale(), 0.005f)
  }

  @Test
  fun ring_jumpsToTheLevel_withAnimationsOff() {
    assertEquals(1.28f, scaleSoonAfterALoudLevel(Motion(enabled = false)), 0.005f)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun stopButton_isReadable_inLightMode() = checkStopButton(dark = false)

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun stopButton_isReadable_inDarkMode() = checkStopButton(dark = true)

  /** Reads the drawn pixels: rc.7 had white on a light fill in dark mode. */
  private fun checkStopButton(dark: Boolean) {
    show(dark = dark)
    val node = rule.onNodeWithTag("live_start_stop").fetchSemanticsNode()
    val view = (node.root as ViewRootForTest).view
    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    rule.runOnUiThread { view.draw(Canvas(bitmap)) }
    val box = node.boundsInRoot
    val icon = Color(bitmap.getPixel(box.center.x.toInt(), box.center.y.toInt()))
    val fill = Color(bitmap.getPixel(box.left.toInt() + 8, box.center.y.toInt()))
    val light = maxOf(icon.luminance(), fill.luminance())
    val dim = minOf(icon.luminance(), fill.luminance())
    val ratio = (light + 0.05f) / (dim + 0.05f)
    assertTrue("contrast $ratio", ratio >= 4.5f)
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    assertEquals(scheme.onSurface, fill)
    assertEquals(scheme.surface, icon)
  }

  private fun textLayouts(): Map<String, TextLayoutResult> =
    rule
      .onAllNodes(
        SemanticsMatcher("has a text layout") {
          it.config.getOrNull(SemanticsActions.GetTextLayoutResult) != null
        },
        useUnmergedTree = true,
      )
      .fetchSemanticsNodes()
      .associate { node ->
        val out = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
        node.config[SemanticsProperties.Text].joinToString() to out.single()
      }

  @Test fun lightMode_usesTheTokens() = checkColours(dark = false)

  @Test fun darkMode_usesTheTokens() = checkColours(dark = true)

  /** ContrastTest proves that these token pairs reach 4.5:1. */
  private fun checkColours(dark: Boolean) {
    show(dark = dark)
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    val colors = if (dark) darkDevCaptionColors() else lightDevCaptionColors()
    fun drawn() = textLayouts().mapValues { (_, layout) -> layout.layoutInput.style.color }
    assertEquals(
      mapOf(
        "42:10" to scheme.onSurface,
        "Deepgram" to colors.onContainerAlt,
        "LLM còn 961" to scheme.onPrimaryContainer,
        "Cỡ chữ" to scheme.onSurface,
        "Tôi đang nói" to scheme.onSurface,
      ),
      drawn(),
    )
    state = listening.copy(selfSpeaking = true)
    rule.waitForIdle()
    assertEquals(colors.onWarning, drawn()["Đang giữ"])
    assertEquals(scheme.onSurfaceVariant, drawn()["Đang tạm ngừng nghe, thả nút để tiếp tục"])
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun doubleFont_cutsNoText_andKeepsTheButtons() {
    state = listening.copy(elapsedSeconds = 3725, usingOffline = true, selfSpeaking = false)
    show(fontScale = 2f)
    val texts = textLayouts()
    assertEquals(5, texts.size)
    texts.forEach { (text, layout) ->
      val paragraph = layout.multiParagraph
      assertFalse("$text loses lines", paragraph.didExceedMaxLines)
      assertTrue("$text height", paragraph.height <= layout.size.height + 1f)
      assertTrue("$text longest word", paragraph.minIntrinsicWidth <= layout.size.width + 1f)
    }
    listOf("live_timer", "live_engine_label", "live_offline_label", "live_captions_slot").forEach {
      rule.onNodeWithTag(it).assertIsDisplayed()
    }
    rule.onNodeWithTag("live_minimise").assertIsDisplayed().performClick()
    assertEquals(1, minimised)
    rule.onNodeWithTag("live_self_speaking").assertIsDisplayed()
    rule.onNodeWithTag("live_start_stop").assertIsDisplayed().performClick()
    assertEquals(1, stops)
    rule.onNodeWithTag("live_text_size").assertIsDisplayed().performClick()
    rule.onNodeWithTag("live_text_size_sheet").assertIsDisplayed()
  }

  private val paused = listening.copy(listen = ListenState.Paused)

  @Test
  fun paused_showsThinBarAndResumeButton() {
    state = paused
    show()
    rule.onNodeWithTag("live_paused_bar").assertIsDisplayed().assertTextEquals("Đã tạm dừng nghe")
    rule.onNodeWithTag("live_resume").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    rule.onNodeWithTag("live_resume").performClick()
    assertEquals(1, resumes)
  }

  @Test
  fun paused_barWinsOverReconnectBar() {
    state = paused.copy(reconnecting = true)
    show()
    rule.onNodeWithTag("live_paused_bar").assertIsDisplayed()
    rule.onNodeWithTag("live_reconnect_bar").assertDoesNotExist()
  }

  @Test
  fun paused_doesNotMoveTheCaptionList() {
    show()
    val before = bounds("live_captions_slot")
    state = paused
    rule.waitForIdle()
    assertEquals(before, bounds("live_captions_slot"))
  }

  @Test
  fun paused_stopAndTextSizeStillWork() {
    state = paused
    show()
    rule.onNodeWithTag("live_start_stop").performClick()
    assertEquals(1, stops)
    rule.onNodeWithTag("live_text_size").assertHasClickAction()
  }

  @Test
  fun paused_selfSpeakingIsShownButDisabled() {
    state = paused
    show()
    rule.onNodeWithTag("live_self_speaking").assertIsDisplayed().assertIsNotEnabled()
  }

  @Test
  fun timerColor_isMutedOnlyWhilePaused() {
    var running = Color.Unspecified
    var muted = Color.Unspecified
    var scheme = Color.Unspecified
    rule.setContent {
      DevCaptionTheme {
        running = timerColor(false)
        muted = timerColor(true)
        scheme = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
      }
    }
    assertEquals(scheme, muted)
    assertTrue(running != muted)
  }

  @Test
  fun paused_atLargeFont_showsChips() {
    state = paused
    show(fontScale = 1.6f)
    rule.onNodeWithTag("live_paused_bar").assertIsDisplayed()
    rule.onNodeWithTag("live_resume").assertIsDisplayed().performClick()
    assertEquals(1, resumes)
  }
}
