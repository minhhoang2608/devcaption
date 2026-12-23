package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveUiStateTest {
  @Test
  fun showStat_whileListeningOrPaused() {
    assertTrue(LiveUiState(listen = ListenState.Listening).showStat)
    assertTrue(LiveUiState(listen = ListenState.Paused).showStat)
  }

  @Test
  fun showStat_falseWhenIdleOrSpeechError() {
    assertFalse(LiveUiState().showStat)
    val err =
      SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.values().first())
    assertFalse(LiveUiState(listen = ListenState.Listening, speechError = err).showStat)
  }

  @Test
  fun showNoCredit_onlyForDeepgramOutOfCreditWithoutSonioxKey() {
    val deepgram = ActiveSpeechEngine.DEEPGRAM
    val error = SpeechUnavailable(deepgram, SpeechUnavailableCause.OutOfCredit, true)
    val state = LiveUiState(speechError = error)
    assertTrue(state.showNoCredit)
    assertFalse(state.copy(noCreditSeen = true).showNoCredit)
    assertFalse(state.copy(listen = ListenState.Listening).showNoCredit)
    assertFalse(LiveUiState().showNoCredit)
    listOf(
        error.copy(sonioxKeyMissing = false),
        error.copy(engine = ActiveSpeechEngine.SONIOX),
        error.copy(cause = SpeechUnavailableCause.Invalid),
      )
      .forEach { assertFalse("$it", LiveUiState(speechError = it).showNoCredit) }
  }

  @Test
  fun showRemainingLlm_falseWhenOfflineOrNull() {
    val s = LiveUiState(listen = ListenState.Listening, remainingLlmCalls = 5)
    assertTrue(s.showRemainingLlm)
    assertFalse(s.copy(usingOffline = true).showRemainingLlm)
    assertFalse(s.copy(remainingLlmCalls = null).showRemainingLlm)
  }

  @Test
  fun latencySeconds_oneDecimalWithComma() {
    assertEquals("1,8", formatLatencySeconds(1_834))
    assertEquals("0,0", formatLatencySeconds(0))
    assertEquals("1,0", formatLatencySeconds(950))
    assertEquals("12,3", formatLatencySeconds(12_345))
  }

  @Test
  fun ringLevel_isFlatWhileSelfSpeaking_andSpeakerHelpers() {
    val ui =
      LiveUiState(
        audioLevel = 0.6f,
        speakers = mapOf(0 to SpeakerInfo("An", true), 1 to SpeakerInfo(null, false)),
      )
    assertEquals(0.6f, ui.ringLevel, 0.001f)
    assertEquals(0f, ui.copy(selfSpeaking = true).ringLevel, 0f)
    assertEquals("An", ui.speakerName(0))
    assertEquals(null, ui.speakerName(1))
    assertEquals(null, ui.speakerName(5))
    assertTrue(ui.isSelf(0))
    assertFalse(ui.isSelf(1))
    assertEquals(ui.captionSizeViSp, ui.captionTextSizeSp)
  }

  @Test
  fun paused_hidesReconnectBar_andItComesBackAfterResume() {
    val s = LiveUiState(listen = ListenState.Listening, reconnecting = true)
    assertTrue(s.showReconnectBar)
    val paused = s.copy(listen = ListenState.Paused)
    assertTrue(paused.paused)
    assertFalse(paused.showReconnectBar)
    assertTrue(paused.copy(listen = ListenState.Listening).showReconnectBar)
  }

  @Test
  fun paused_keepsSelfSpeakingButton_butDisablesIt() {
    val paused = LiveUiState(listen = ListenState.Paused)
    assertTrue(paused.showSelfSpeakingButton)
    assertFalse(paused.selfSpeakingEnabled)
    assertFalse(paused.showSelfSpeakingStatus)
    assertTrue(LiveUiState(listen = ListenState.Listening).selfSpeakingEnabled)
    assertFalse(LiveUiState().showSelfSpeakingButton)
  }
}
