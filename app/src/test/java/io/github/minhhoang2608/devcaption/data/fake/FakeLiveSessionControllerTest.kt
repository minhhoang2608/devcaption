package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeLiveSessionControllerTest {
  private fun TestScope.ctl() = FakeLiveSessionController(this)

  @Test
  fun startGoesListeningAndTimerCounts() = runTest {
    val c = ctl()
    assertEquals(ListenState.Idle, c.state.value)
    c.start()
    assertEquals(ListenState.Listening, c.state.value)
    assertEquals(0, c.elapsedSeconds.value)
    advanceTimeBy(1001)
    assertEquals(1, c.elapsedSeconds.value)
    advanceTimeBy(1000)
    assertEquals(2, c.elapsedSeconds.value)
    c.stop()
  }

  @Test
  fun pauseFreezesTimer() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(2001)
    c.pause()
    assertEquals(ListenState.Paused, c.state.value)
    advanceTimeBy(5000)
    assertEquals(2, c.elapsedSeconds.value)
  }

  @Test
  fun resumeContinuesTimer() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(2001)
    c.pause()
    c.resume()
    assertEquals(ListenState.Listening, c.state.value)
    advanceTimeBy(1001)
    assertEquals(3, c.elapsedSeconds.value)
    c.stop()
  }

  @Test
  fun stopReturnsIdleAndKeepsTimerUntilNextStart() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(3001)
    c.stop()
    assertEquals(ListenState.Idle, c.state.value)
    assertEquals(3, c.elapsedSeconds.value)
    advanceTimeBy(5000)
    runCurrent()
    assertEquals(3, c.elapsedSeconds.value)
  }

  @Test
  fun startAfterStop_beginsNewSession() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(2_001)
    c.stop()
    assertEquals(1, c.captions.value.size)
    assertEquals(1, c.sessionNumber.value)
    c.start()
    assertEquals(0, c.captions.value.size)
    assertEquals(0, c.elapsedSeconds.value)
    assertEquals(2, c.sessionNumber.value)
    assertNull(c.continuedSessionId.value)
    c.stop()
  }

  @Test
  fun continueSession_timerStartsFromStoredDuration_andIgnoredUnlessIdle() = runTest {
    val c = FakeLiveSessionController(this, durationFor = { if (it == 7L) 100 else 0 })
    c.continueSession(7)
    assertEquals(7L, c.continuedSessionId.value)
    assertEquals(1, c.sessionNumber.value)
    assertEquals(100, c.elapsedSeconds.value)
    advanceTimeBy(2_001)
    assertEquals(102, c.elapsedSeconds.value)
    c.continueSession(8)
    assertEquals(7L, c.continuedSessionId.value)
    assertEquals(1, c.sessionNumber.value)
    c.stop()
    c.start()
    assertNull(c.continuedSessionId.value)
    c.stop()
  }

  @Test
  fun invalidTransitionsAreNoOps() = runTest {
    val c = ctl()
    c.pause()
    c.resume()
    assertEquals(ListenState.Idle, c.state.value)
    c.start()
    c.resume()
    c.start()
    assertEquals(ListenState.Listening, c.state.value)
    c.stop()
  }

  @Test
  fun audioLevelPositiveWhileListeningZeroWhenIdle() = runTest {
    val c = ctl()
    assertEquals(0f, c.audioLevel.value)
    c.start()
    assertEquals(0.6f, c.audioLevel.value)
    c.stop()
    assertEquals(0f, c.audioLevel.value)
  }

  @Test
  fun captionsAppendWhileListeningAndSurviveStop() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(2001)
    assertEquals(1, c.captions.value.size)
    advanceTimeBy(2000)
    assertEquals(2, c.captions.value.size)
    c.stop()
    assertEquals(2, c.captions.value.size)
  }

  @Test
  fun selfSpeakingMutesLevelButSessionContinues() = runTest {
    val c = ctl()
    c.start()
    c.setSelfSpeaking(true)
    assertTrue(c.selfSpeaking.value)
    assertEquals(0f, c.audioLevel.value)
    advanceTimeBy(2001)
    assertEquals(2, c.elapsedSeconds.value)
    assertEquals(1, c.captions.value.size)
    assertEquals(ListenState.Listening, c.state.value)
    c.setSelfSpeaking(false)
    assertEquals(0.6f, c.audioLevel.value)
    c.stop()
  }

  @Test
  fun defaultsAreConnectedAndOnline() = runTest {
    val c = ctl()
    assertEquals(ConnectionState.Connected, c.connection.value)
    assertEquals(false, c.usingOffline.value)
  }

  @Test
  fun disconnectWhileListeningEmitsReconnecting1() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(2001)
    c.simulateDisconnect()
    assertEquals(ConnectionState.Reconnecting(1), c.connection.value)
    assertEquals(ListenState.Listening, c.state.value)
    advanceTimeBy(1000)
    assertEquals(3, c.elapsedSeconds.value)
    c.stop()
  }

  @Test
  fun startsOnDeepgramWithNoError() = runTest {
    val c = ctl()
    assertEquals(ActiveSpeechEngine.DEEPGRAM, c.activeEngine.value)
    assertNull(c.speechError.value)
  }

  @Test
  fun switchToSonioxKeepsCaptions() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(2001)
    val before = c.captions.value
    assertEquals(1, before.size)
    c.switchTo(ActiveSpeechEngine.SONIOX)
    assertEquals(ActiveSpeechEngine.SONIOX, c.activeEngine.value)
    assertEquals(before, c.captions.value)
    advanceTimeBy(2000)
    assertEquals(2, c.captions.value.size)
    assertEquals(before, c.captions.value.take(1))
    c.stop()
  }

  @Test
  fun selfSpeakingIgnoredWhenIdleOrPausedAndResetByStop() = runTest {
    val c = ctl()
    c.setSelfSpeaking(true)
    assertFalse(c.selfSpeaking.value)
    c.start()
    c.pause()
    c.setSelfSpeaking(true)
    assertFalse(c.selfSpeaking.value)
    c.resume()
    c.setSelfSpeaking(true)
    c.stop()
    assertFalse(c.selfSpeaking.value)
    c.stop()
  }

  @Test
  fun exposesEachUnavailableCause() = runTest {
    val c = ctl()
    for (cause in SpeechUnavailableCause.values()) {
      val e = SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, cause)
      c.failSpeech(e)
      assertEquals(e, c.speechError.value)
    }
    c.failSpeech(null)
    assertNull(c.speechError.value)
  }

  @Test
  fun restartResetsToDeepgram() = runTest {
    val c = ctl()
    c.start()
    c.switchTo(ActiveSpeechEngine.SONIOX)
    c.failSpeech(SpeechUnavailable(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.NoKey))
    c.stop()
    c.start()
    assertEquals(ActiveSpeechEngine.DEEPGRAM, c.activeEngine.value)
    assertNull(c.speechError.value)
    c.stop()
  }

  @Test
  fun reconnectRestoresConnectedAndLeavesSessionUntouched() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(2001)
    val state = c.state.value
    val elapsed = c.elapsedSeconds.value
    val captions = c.captions.value
    c.simulateDisconnect()
    c.simulateReconnected()
    assertEquals(ConnectionState.Connected, c.connection.value)
    assertEquals(state, c.state.value)
    assertEquals(elapsed, c.elapsedSeconds.value)
    assertEquals(captions, c.captions.value)
    c.stop()
  }

  @Test
  fun repeatedDisconnectIncrementsAttempt() = runTest {
    val c = ctl()
    c.start()
    c.simulateDisconnect()
    c.simulateDisconnect()
    assertEquals(ConnectionState.Reconnecting(2), c.connection.value)
    c.stop()
  }

  @Test
  fun disconnectWhileIdleIsNoOp() = runTest {
    val c = ctl()
    c.simulateDisconnect()
    assertEquals(ConnectionState.Connected, c.connection.value)
  }

  @Test
  fun setUsingOfflineIsObservable() = runTest {
    val c = ctl()
    c.setUsingOffline(true)
    assertEquals(true, c.usingOffline.value)
    c.setUsingOffline(false)
    assertEquals(false, c.usingOffline.value)
  }

  @Test
  fun stopWhileReconnectingResetsAll() = runTest {
    val c = ctl()
    c.start()
    c.simulateDisconnect()
    c.setUsingOffline(true)
    c.stop()
    assertEquals(ListenState.Idle, c.state.value)
    assertEquals(ConnectionState.Connected, c.connection.value)
    assertEquals(false, c.usingOffline.value)
  }

  @Test
  fun failSpeechWhileListeningStopsAndKeepsError() = runTest {
    val c = ctl()
    c.start()
    advanceTimeBy(5100)
    val captions = c.captions.value
    val e = SpeechUnavailable(ActiveSpeechEngine.SONIOX, SpeechUnavailableCause.OutOfCredit)
    c.failSpeech(e)
    assertEquals(ListenState.Idle, c.state.value)
    assertEquals(e, c.speechError.value)
    assertEquals(captions, c.captions.value)
  }
}
