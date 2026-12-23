package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveScreenTest {
  @get:Rule val rule = createComposeRule()

  private var taps = 0
  private var settings = 0
  private var openSettings = 0

  private fun show(state: LiveUiState, level: () -> Float = { 0f }) =
    rule.setContent {
      DevCaptionTheme {
        LiveScreen(state, { taps++ }, { openSettings++ }, { settings++ }, audioLevel = level)
      }
    }

  /** The drawn size of the ring compared with its size at scale 1. */
  private fun levelScale(): Float {
    val ring = rule.onNodeWithTag("live_level").fetchSemanticsNode()
    return ring.boundsInRoot.width / ring.size.width
  }

  @Test
  fun idle_showsStart_noLevel_andClicks() {
    show(LiveUiState())
    rule.onNodeWithText("Bắt đầu nghe").assertIsDisplayed().performClick()
    rule.onNodeWithTag("live_level").assertDoesNotExist()
    rule.onNodeWithTag("live_captions_slot").assertDoesNotExist()
    assertEquals(1, taps)
  }

  @Test
  fun captions_haveTheDesignPadding_betweenTopRowAndControlBar() {
    show(LiveUiState(listen = ListenState.Listening))
    val screen = rule.onNodeWithTag("screen_live").getUnclippedBoundsInRoot()
    val slot = rule.onNodeWithTag("live_captions_slot").getUnclippedBoundsInRoot()
    val bar = rule.onNodeWithTag("live_control_bar").getUnclippedBoundsInRoot()
    assertEquals(12f, (slot.left - screen.left).value, 0.5f)
    assertEquals(12f, (screen.right - slot.right).value, 0.5f)
    assertEquals(14f, (bar.top - slot.bottom).value, 0.5f)
    assertEquals(12f, (screen.bottom - bar.bottom).value, 0.5f)
  }

  @Test
  fun listening_showsStopAndLevel() {
    show(LiveUiState(listen = ListenState.Listening)) { 0.6f }
    rule.onNodeWithContentDescription("Dừng nghe").assertIsDisplayed()
    assertEquals(1.168f, levelScale(), 0.005f)
  }

  @Test
  fun level_isClamped() {
    show(LiveUiState(listen = ListenState.Listening)) { 3f }
    assertEquals(1.28f, levelScale(), 0.005f)
  }

  @Test
  fun levelChange_movesTheRing_withoutANewScreenState() {
    val level = mutableStateOf(0.2f)
    var screens = 0
    rule.setContent {
      DevCaptionTheme {
        screens++
        LiveScreen(
          LiveUiState(listen = ListenState.Listening),
          {},
          {},
          {},
          audioLevel = { level.value },
        )
      }
    }
    assertEquals(1.056f, levelScale(), 0.005f)
    val before = screens
    level.value = 0.8f
    rule.waitForIdle()
    assertEquals(1.224f, levelScale(), 0.005f)
    assertEquals(before, screens)
  }

  @Test
  fun micDenied_showsExplanation_andOpensSettings() {
    show(LiveUiState(micDenied = true))
    rule.onNodeWithText("Cần quyền micro").assertIsDisplayed()
    rule
      .onNodeWithText("DevCaption cần micro để nghe cuộc họp và hiện phụ đề tiếng Việt.")
      .assertIsDisplayed()
    rule.onNodeWithTag("live_start_stop").assertDoesNotExist()
    rule.onNodeWithText("Mở Cài đặt hệ thống").performScrollTo().performClick()
    assertTrue(settings == 1)
  }

  @Test
  fun timer_showsHoursToo() {
    show(LiveUiState(ListenState.Listening, 3725))
    rule.onNodeWithTag("live_timer").assertIsDisplayed().assertTextEquals("1:02:05")
  }

  @Test
  fun timerLabel_matchesMaestroContract() {
    assertEquals("00:00", LiveUiState(ListenState.Idle, 0).timerLabel)
    assertEquals("00:09", LiveUiState(ListenState.Listening, 9).timerLabel)
    assertEquals("00:09", LiveUiState(ListenState.Paused, 9).timerLabel)
    // Maestro `text` is a full-string regex match: see .maestro/live-start-stop.yaml
    assertTrue(Regex("00:0[2-9]").matches(LiveUiState(ListenState.Listening, 2).timerLabel))
    assertTrue(!Regex("00:0[2-9]").matches(LiveUiState(ListenState.Listening, 1).timerLabel))
  }

  @Test
  fun reconnecting_showsBar_connected_hidesIt() {
    show(LiveUiState(listen = ListenState.Listening, reconnecting = true))
    rule.onNodeWithTag("live_reconnect_bar").assertIsDisplayed()
    rule.onNodeWithText("Mất kết nối, đang thử lại").assertIsDisplayed()
    rule.onNodeWithTag("live_captions_slot").assertExists()
  }

  @Test
  fun connected_hidesBar() {
    show(LiveUiState(listen = ListenState.Listening))
    rule.onNodeWithTag("live_reconnect_bar").assertDoesNotExist()
  }

  @Test
  fun offline_showsLabel_online_hidesIt() {
    show(LiveUiState(listen = ListenState.Listening, usingOffline = true))
    rule.onNodeWithTag("live_offline_label").assertIsDisplayed()
    rule.onNodeWithText("Đang dùng offline").assertIsDisplayed()
  }

  @Test
  fun offline_showsTheReason_afterATapOnTheChip() {
    show(
      LiveUiState(
        listen = ListenState.Listening,
        usingOffline = true,
        offlineReason = LiveWarning.PerMinuteLimit,
      )
    )
    rule.onNodeWithText("Đang dùng offline").assertIsDisplayed().performClick()
    rule.onNodeWithText("Offline: quá 18 lượt dịch/phút").assertIsDisplayed()
  }

  @Test
  fun online_noOfflineLabel() {
    show(LiveUiState(listen = ListenState.Listening))
    rule.onNodeWithTag("live_offline_label").assertDoesNotExist()
    rule.onNodeWithTag("live_stat").assertExists()
  }

  @Test
  fun listening_deepgram_showsStatWithEngineName() {
    show(LiveUiState(listen = ListenState.Listening))
    rule.onNodeWithText("Deepgram").assertIsDisplayed()
  }

  @Test
  fun soniox_statShowsSonioxInsteadOfDeepgram() {
    show(LiveUiState(listen = ListenState.Listening, activeEngine = ActiveSpeechEngine.SONIOX))
    rule.onNodeWithTag("live_soniox_label").assertExists()
    rule.onNodeWithText("Deepgram").assertDoesNotExist()
  }

  @Test
  fun listening_showsRemainingLlmCalls() {
    show(LiveUiState(listen = ListenState.Listening, remainingLlmCalls = 412))
    rule.onNodeWithText("LLM còn 412").assertIsDisplayed()
  }

  @Test
  fun offline_replacesRemainingWithOfflineLabel() {
    show(LiveUiState(listen = ListenState.Listening, usingOffline = true, remainingLlmCalls = 0))
    rule.onNodeWithTag("live_offline_label").assertExists()
    rule.onNodeWithTag("live_llm_remaining").assertDoesNotExist()
  }

  @Test
  fun idle_hidesStat() {
    show(LiveUiState())
    rule.onNodeWithTag("live_stat").assertDoesNotExist()
  }

  @Test
  fun stopTapWhileReconnecting_invokesCallback() {
    show(LiveUiState(listen = ListenState.Listening, reconnecting = true))
    rule.onNodeWithTag("live_start_stop").performClick()
    assertEquals(1, taps)
  }

  private fun err(e: ActiveSpeechEngine, c: SpeechUnavailableCause) =
    LiveUiState(speechError = SpeechUnavailable(e, c))

  @Test
  fun soniox_showsLabel_deepgram_doesNot() {
    show(LiveUiState(listen = ListenState.Listening, activeEngine = ActiveSpeechEngine.SONIOX))
    rule.onNodeWithText("Đang dùng Soniox (dự phòng)").assertIsDisplayed()
  }

  @Test
  fun deepgram_noSonioxLabel() {
    show(LiveUiState(listen = ListenState.Listening))
    rule.onNodeWithTag("live_soniox_label").assertDoesNotExist()
  }

  @Test
  fun speechErrors_showExactTexts_andOpenSettings() {
    show(err(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.OutOfCredit))
    rule.onNodeWithText("Hết credit Soniox.").assertIsDisplayed()
    rule.onNodeWithTag("live_open_settings").performClick()
    assertEquals(1, openSettings)
  }

  @Test
  fun speechError_noKeyDeepgram() {
    show(err(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.NoKey))
    rule.onNodeWithText("Chưa có API key Deepgram, nhập key trong Cài đặt.").assertIsDisplayed()
  }

  @Test
  fun speechError_invalidSoniox() {
    show(err(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.Invalid))
    rule.onNodeWithText("API key Soniox không hợp lệ, kiểm tra trong Cài đặt.").assertIsDisplayed()
  }

  @Test
  fun speechError_startStillWorks_noLevel_noReconnectBar() {
    show(err(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.Invalid).copy(reconnecting = true))
    rule.onNodeWithTag("live_speech_error").assertIsDisplayed()
    rule.onNodeWithTag("live_reconnect_bar").assertDoesNotExist()
    rule.onNodeWithTag("live_level").assertDoesNotExist()
    rule.onNodeWithTag("live_start_stop").performClick()
    assertEquals(1, taps)
  }

  @Test
  fun speechErrors_allSixTexts() {
    val e = ActiveSpeechEngine.entries
    val table =
      mapOf(
        Triple(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.NoKey, 0) to
          "Chưa có API key Soniox, nhập key trong Cài đặt.",
        Triple(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.NoKey, 0) to
          "Chưa có API key Deepgram, nhập key trong Cài đặt.",
        Triple(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.Invalid, 0) to
          "API key Soniox không hợp lệ, kiểm tra trong Cài đặt.",
        Triple(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.Invalid, 0) to
          "API key Deepgram không hợp lệ, kiểm tra trong Cài đặt.",
        Triple(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.OutOfCredit, 0) to
          "Hết credit Soniox.",
        Triple(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit, 0) to
          "Hết credit Deepgram.",
      )
    assertEquals(e.size * 3, table.size)
    val state = mutableStateOf(LiveUiState())
    rule.setContent { DevCaptionTheme { LiveScreen(state.value, {}, {}, {}) } }
    table.forEach { (key, text) ->
      state.value = err(key.first, key.second)
      rule.waitForIdle()
      rule.onNodeWithText(text).assertIsDisplayed()
    }
  }

  private val caption = Caption(1, 0, "Let us ship it", "Chốt phát hành nhé", null, false)

  @Test
  fun soniox_labelAndCaptionsTogether() {
    show(
      LiveUiState(
        listen = ListenState.Listening,
        activeEngine = ActiveSpeechEngine.SONIOX,
        captions = listOf(caption),
      )
    )
    rule.onNodeWithTag("live_soniox_label").assertIsDisplayed()
    rule.onNodeWithText("Chốt phát hành nhé").assertIsDisplayed()
  }

  @Test
  fun deepgram_captionsWithoutLabel() {
    show(LiveUiState(listen = ListenState.Listening, captions = listOf(caption)))
    rule.onNodeWithTag("live_soniox_label").assertDoesNotExist()
    rule.onNodeWithText("Chốt phát hành nhé").assertIsDisplayed()
  }

  @Test
  fun selfSpeakingButton_onlyWhileListening() {
    show(LiveUiState(listen = ListenState.Idle))
    rule.onNodeWithTag("live_self_speaking").assertDoesNotExist()
  }

  @Test
  fun selfSpeakingButton_shownButDisabledWhenPaused() {
    show(LiveUiState(listen = ListenState.Paused))
    rule.onNodeWithTag("live_self_speaking").assertIsDisplayed().assertIsNotEnabled()
  }

  @Test
  fun selfSpeakingButton_shownWhenListening() {
    show(LiveUiState(listen = ListenState.Listening))
    rule.onNodeWithTag("live_self_speaking").assertIsDisplayed()
  }

  @Test
  fun latency_shownUnderTranslatedCardsOnlyWhenSwitchedOn() {
    val timed = caption.copy(source = CaptionSource.Online, latencyMs = 1_834)
    val state =
      mutableStateOf(LiveUiState(listen = ListenState.Listening, captions = listOf(timed)))
    rule.setContent { DevCaptionTheme { LiveScreen(state.value, {}, {}, {}) } }
    rule.onNodeWithTag("caption_latency").assertDoesNotExist()
    state.value = state.value.copy(showLatency = true)
    rule.waitForIdle()
    rule.onNodeWithText("Dịch sau 1,8 giây · online").assertIsDisplayed()
  }
}
