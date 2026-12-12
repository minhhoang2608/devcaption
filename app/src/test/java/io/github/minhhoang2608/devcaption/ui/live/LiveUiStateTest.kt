package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ListenState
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
  fun showRemainingLlm_falseWhenOfflineOrNull() {
    val s = LiveUiState(listen = ListenState.Listening, remainingLlmCalls = 5)
    assertTrue(s.showRemainingLlm)
    assertFalse(s.copy(usingOffline = true).showRemainingLlm)
    assertFalse(s.copy(remainingLlmCalls = null).showRemainingLlm)
  }

  @Test
  fun showNewSession_onlyWhenStoppedWithCaptions() {
    val caption = Caption(1, 0, "Hello.", null, null, false)
    assertTrue(LiveUiState(captions = listOf(caption)).showNewSession)
    assertFalse(LiveUiState().showNewSession)
    assertFalse(
      LiveUiState(listen = ListenState.Listening, captions = listOf(caption)).showNewSession
    )
    assertFalse(LiveUiState(listen = ListenState.Paused, captions = listOf(caption)).showNewSession)
  }

  @Test
  fun latencySeconds_oneDecimalWithComma() {
    assertEquals("1,8", formatLatencySeconds(1_834))
    assertEquals("0,0", formatLatencySeconds(0))
    assertEquals("1,0", formatLatencySeconds(950))
    assertEquals("12,3", formatLatencySeconds(12_345))
  }
}
