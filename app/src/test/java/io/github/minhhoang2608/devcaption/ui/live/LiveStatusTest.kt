package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.ui.a11y.checkControl
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Connection, Soniox and offline status while listening (mockups LiveReconnecting, LiveSoniox). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveStatusTest {
  @get:Rule val rule = createComposeRule()

  private val listening =
    LiveUiState(
      ListenState.Listening,
      elapsedSeconds = 42 * 60 + 10,
      remainingLlmCalls = 961,
      captions =
        List(12) {
          Caption(it + 1L, it % 2, "Sentence $it.", "Câu số $it.", CaptionSource.Online, false)
        },
    )
  private val offline = listening.copy(usingOffline = true, offlineReason = LiveWarning.DailyCap)
  private var state by mutableStateOf(listening)

  /** The density is 1, so pixels are dp. */
  private fun show(fontScale: Float = 1f, dark: Boolean = false) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) { LiveScreen(state, {}, {}, {}) }
      }
    }

  private fun update(new: LiveUiState) {
    state = new
    rule.waitForIdle()
  }

  private fun tapOffline() = rule.onNodeWithTag("live_offline_label").performClick()

  private fun textColor(tag: String): Color {
    val out = mutableListOf<TextLayoutResult>()
    val config = rule.onNodeWithTag(tag).fetchSemanticsNode().config
    config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
    return out.single().layoutInput.style.color
  }

  @Test
  fun reconnecting_showsTheBar_betweenTopRowAndCaptions() {
    show()
    rule.onNodeWithTag("live_reconnect_bar").assertDoesNotExist()
    update(listening.copy(reconnecting = true))
    rule
      .onNodeWithTag("live_reconnect_bar")
      .assertIsDisplayed()
      .assertTextEquals("Mất kết nối, đang thử lại")
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    val bar = rule.onNodeWithTag("live_reconnect_bar").getUnclippedBoundsInRoot()
    val timer = rule.onNodeWithTag("live_timer").getUnclippedBoundsInRoot()
    val captions = rule.onNodeWithTag("live_captions_slot").getUnclippedBoundsInRoot()
    assertTrue(timer.bottom <= bar.top)
    assertTrue(bar.bottom <= captions.top)
    update(listening)
    rule.onNodeWithTag("live_reconnect_bar").assertDoesNotExist()
  }

  @Test
  fun soniox_showsItsChip_insteadOfDeepgram() {
    show()
    rule.onNodeWithTag("live_soniox_label").assertDoesNotExist()
    update(listening.copy(activeEngine = ActiveSpeechEngine.SONIOX))
    rule
      .onNodeWithTag("live_soniox_label")
      .assertIsDisplayed()
      .assertTextEquals("Đang dùng Soniox (dự phòng)")
    rule.onNodeWithTag("live_engine_label").assertDoesNotExist()
    rule.onNodeWithTag("live_llm_remaining").assertIsDisplayed()
  }

  @Test
  fun offlineChip_showsTheReasonOfEveryWarning_afterATap() {
    show()
    val reasons =
      mapOf(
        LiveWarning.PerMinuteLimit to "Offline: quá 18 lượt dịch/phút",
        LiveWarning.DailyCap to "Offline: hết lượt dịch hôm nay",
        LiveWarning.OfflineOnly to "Offline: đang bật chỉ dùng offline",
        LiveWarning.NoKey to "Offline: chưa có khóa OpenRouter",
        LiveWarning.InvalidKey to "Offline: khóa OpenRouter không hợp lệ",
        LiveWarning.Timeout to "Offline: mô hình phản hồi quá 6 giây",
        LiveWarning.ModelError to "Offline: mô hình lỗi, đang dùng ML Kit",
        LiveWarning.OfflinePackMissing to "Offline: chưa tải gói dịch offline",
      )
    assertEquals(LiveWarning.entries.toSet(), reasons.keys)
    reasons.forEach { (reason, text) ->
      update(offline.copy(offlineReason = reason))
      rule
        .onNodeWithTag("live_offline_label")
        .assertIsDisplayed()
        .assertTextEquals("Đang dùng offline")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
      rule.onNodeWithTag("live_offline_reason").assertDoesNotExist()
      tapOffline()
      rule.onNodeWithTag("live_offline_reason").assertIsDisplayed().assertTextEquals(text)
      tapOffline()
      rule.onNodeWithTag("live_offline_reason").assertDoesNotExist()
    }
  }

  @Test
  fun offlineReason_closesWhenTranslationIsOnlineAgain() {
    state = offline
    show()
    tapOffline()
    rule.onNodeWithTag("live_offline_reason").assertIsDisplayed()
    update(listening)
    rule.onNodeWithTag("live_offline_reason").assertDoesNotExist()
    rule.onNodeWithTag("live_offline_label").assertDoesNotExist()
    update(offline)
    rule.onNodeWithTag("live_offline_reason").assertDoesNotExist()
  }

  @Test
  fun offlineWithoutAKnownReason_isNotAButton() {
    state = offline.copy(offlineReason = null)
    show()
    rule.onNodeWithTag("live_offline_label").assertIsDisplayed().assertHasNoClickAction()
  }

  @Test
  fun atMostOneBar_theLostConnectionTakesOver_andATapShowsTheReason() {
    state = offline
    show()
    tapOffline()
    update(offline.copy(reconnecting = true))
    rule.onNodeWithTag("live_reconnect_bar").assertIsDisplayed()
    rule.onNodeWithTag("live_offline_reason").assertDoesNotExist()
    tapOffline()
    rule.onNodeWithTag("live_offline_reason").assertIsDisplayed()
    rule.onNodeWithTag("live_reconnect_bar").assertDoesNotExist()
    tapOffline()
    rule.onNodeWithTag("live_reconnect_bar").assertIsDisplayed()
  }

  @Test fun colours_followTheTokens_inLightMode() = checkColours(dark = false)

  @Test fun colours_followTheTokens_inDarkMode() = checkColours(dark = true)

  /** ContrastTest proves that these token pairs reach 4.5:1. */
  private fun checkColours(dark: Boolean) {
    state = offline.copy(activeEngine = ActiveSpeechEngine.SONIOX, reconnecting = true)
    show(dark = dark)
    val colors = if (dark) darkDevCaptionColors() else lightDevCaptionColors()
    assertEquals(colors.onWarning, textColor("live_soniox_label"))
    assertEquals(colors.onWarning, textColor("live_offline_label"))
    assertEquals(colors.onAlert, textColor("live_reconnect_bar"))
    tapOffline()
    assertEquals(colors.onWarning, textColor("live_offline_reason"))
  }

  @Test
  fun offlineChip_hasALargeTouchTarget() {
    state = offline.copy(activeEngine = ActiveSpeechEngine.SONIOX)
    show()
    rule.checkControl(hasTestTag("live_offline_label"), "offline chip")
  }

  @Test
  fun doubleFont_showsTheWholeStatusInOneLine() {
    state = offline.copy(activeEngine = ActiveSpeechEngine.SONIOX, reconnecting = true)
    show(fontScale = 2f)
    rule
      .onNodeWithTag("live_reconnect_bar")
      .assertIsDisplayed()
      .assertTextEquals("Mất kết nối, đang thử lại")
    rule.onNodeWithTag("live_soniox_label").performScrollTo().assertIsDisplayed()
    rule.checkControl(hasTestTag("live_offline_label"), "offline chip")
    tapOffline()
    rule.onNodeWithTag("live_offline_reason").assertIsDisplayed().performClick()
    rule.onNodeWithTag("live_offline_reason").assertDoesNotExist()
    rule.onNodeWithTag("live_reconnect_bar").assertIsDisplayed()
  }

  @Test fun captionsStayInPlace() = checkCaptionsStay(1f)

  @Test
  @Config(qualifiers = "w320dp-h640dp")
  fun captionsStayInPlace_onASmallPhone() = checkCaptionsStay(1f)

  @Test fun captionsStayInPlace_atALargerFont() = checkCaptionsStay(1.3f)

  @Test fun captionsStayInPlace_atDoubleFont() = checkCaptionsStay(2f)

  /** After an hour the timer "1:02:05" leaves the least room for the chips. */
  @Test
  @Config(qualifiers = "w320dp-h640dp")
  fun captionsStayInPlace_afterAnHour_onASmallPhone() = checkCaptionsStay(1f, 3725, "1:02:05")

  @Test
  @Config(qualifiers = "w320dp-h640dp")
  fun captionsStayInPlace_afterAnHour_onASmallPhone_atALargerFont() =
    checkCaptionsStay(1.3f, 3725, "1:02:05")

  /** The list itself and every caption on the screen, by position. */
  private fun captionBounds(): List<Rect> =
    listOf("live_captions_slot", "caption_item").flatMap { tag ->
      rule.onAllNodesWithTag(tag).fetchSemanticsNodes().map { it.boundsInRoot }
    }

  private fun checkCaptionsStay(
    fontScale: Float,
    seconds: Int = 42 * 60 + 10,
    timer: String = "42:10",
  ) {
    val base = listening.copy(elapsedSeconds = seconds)
    state = base
    show(fontScale)
    rule.waitForIdle()
    rule.onNodeWithTag("live_timer").assertIsDisplayed().assertTextEquals(timer)
    val atTheEnd = captionBounds()
    assertTrue("captions on the screen", atTheEnd.size > 1)
    checkEveryStatus(base, atTheEnd, chipLine = fontScale > 1.3f)
    rule.onNodeWithTag("live_captions_slot").performTouchInput { swipeDown() }
    rule.waitForIdle()
    val scrolledUp = captionBounds()
    assertNotEquals("the list scrolled", atTheEnd, scrolledUp)
    checkEveryStatus(base, scrolledUp, chipLine = fontScale > 1.3f)
  }

  private fun checkEveryStatus(base: LiveUiState, before: List<Rect>, chipLine: Boolean) {
    val offline = base.copy(usingOffline = true, offlineReason = LiveWarning.DailyCap)
    val soniox = ActiveSpeechEngine.SONIOX
    listOf(
        "one chip" to base.copy(remainingLlmCalls = null),
        "reconnecting" to base.copy(reconnecting = true),
        "soniox" to base.copy(activeEngine = soniox),
        "offline" to offline,
        "all" to offline.copy(activeEngine = soniox, reconnecting = true),
      )
      .forEach { (name, status) ->
        update(status)
        assertEquals(name, before, captionBounds())
        if (status.showOfflineLabel) {
          if (chipLine) rule.onNodeWithTag("live_offline_label").performScrollTo()
          tapOffline()
          rule.onNodeWithTag("live_offline_reason").assertIsDisplayed()
          assertEquals("$name, reason open", before, captionBounds())
        }
        update(base)
        assertEquals("$name gone", before, captionBounds())
      }
  }
}
