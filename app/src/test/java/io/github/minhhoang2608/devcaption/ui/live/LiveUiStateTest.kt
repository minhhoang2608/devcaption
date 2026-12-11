package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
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
}
