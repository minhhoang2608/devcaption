package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealLiveSessionControllerFailoverTest {
  private class Script(
    val run: suspend kotlinx.coroutines.flow.FlowCollector<SpeechEvent>.() -> Unit
  ) : SpeechEngine {
    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> = flow { run() }

    override fun close() = Unit
  }

  private val launcher =
    object : LiveServiceLauncher {
      override fun startService() = Unit

      override fun stopService() = Unit
    }

  private fun TestScope.controller(
    deepgram: () -> SpeechEngine,
    soniox: () -> SpeechEngine,
    hasKey: suspend (KeyService) -> Boolean = { true },
  ) =
    RealLiveSessionController(
      FakeAudioSource(),
      deepgram,
      FakeLiveTranslator(),
      FakeRateLimiter(),
      launcher,
      backgroundScope,
      FakeUsageCounter(),
      Clock.systemUTC(),
      FakeSettingsRepository(),
      sonioxFactory = soniox,
      hasKey = hasKey,
    )

  private val dgQuota = {
    Script {
      emit(SpeechEvent.Final("One.", 0))
      emit(SpeechEvent.Final("Two.", 0))
      emit(SpeechEvent.Failed("quota", SpeechFailureKind.QuotaExhausted))
    }
  }
  private val sxHold = { Script { awaitCancellation() } }

  @Test
  fun switchKeepsCaptionsAndSession() = runTest {
    val c = controller(dgQuota, sxHold)
    c.start()
    advanceTimeBy(500)
    runCurrent()
    assertEquals(ListenState.Listening, c.state.value)
    assertEquals(ActiveSpeechEngine.SONIOX, c.activeEngine.value)
    assertEquals(listOf("One.", "Two."), c.captions.value.map { it.english })
    assertNull(c.speechError.value)
  }

  @Test
  fun outOfCreditWithoutSonioxKeyStopsListeningWithError() = runTest {
    val c = controller(dgQuota, sxHold) { it != KeyService.SONIOX }
    c.start()
    advanceTimeBy(500)
    runCurrent()
    assertEquals(ListenState.Idle, c.state.value)
    assertEquals(
      SpeechUnavailable(
        ActiveSpeechEngine.DEEPGRAM,
        SpeechUnavailableCause.OutOfCredit,
        sonioxKeyMissing = true,
      ),
      c.speechError.value,
    )
    assertEquals(2, c.captions.value.size)
  }

  @Test
  fun startAfterStopStartsOnDeepgramAndClearsError() = runTest {
    val c = controller(dgQuota, sxHold) { it != KeyService.SONIOX }
    c.start()
    advanceTimeBy(500)
    runCurrent()
    c.start()
    assertNull(c.speechError.value)
    assertEquals(ActiveSpeechEngine.DEEPGRAM, c.activeEngine.value)
    c.stop()
  }

  private suspend fun TestScope.outOfCreditController(): RealLiveSessionController {
    val c = controller(dgQuota, sxHold) { it != KeyService.SONIOX }
    c.start()
    advanceTimeBy(500)
    runCurrent()
    assertEquals(SpeechUnavailableCause.OutOfCredit, c.speechError.value?.cause)
    return c
  }

  @Test
  fun clearSpeechErrorForTheEngineServiceClearsTheError() = runTest {
    val c = outOfCreditController()
    c.clearSpeechError(KeyService.DEEPGRAM)
    assertNull(c.speechError.value)
  }

  @Test
  fun clearSpeechErrorForOtherServicesKeepsTheError() = runTest {
    val c = outOfCreditController()
    c.clearSpeechError(KeyService.SONIOX)
    c.clearSpeechError(KeyService.OPENROUTER)
    assertEquals(ActiveSpeechEngine.DEEPGRAM, c.speechError.value?.engine)
  }

  @Test
  fun clearSpeechErrorIsANoOpWhileListening() = runTest {
    val c = controller(sxHold, sxHold)
    c.start()
    runCurrent()
    c.clearSpeechError(KeyService.DEEPGRAM)
    assertEquals(ListenState.Listening, c.state.value)
    assertNull(c.speechError.value)
    c.stop()
  }
}
