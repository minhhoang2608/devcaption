package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealLiveSessionControllerTest {
  private class RecordingSpeech : SpeechEngine {
    var frames = 0
    var closed = false

    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> =
      audio
        .onEach { frames++ }
        .let { src ->
          kotlinx.coroutines.flow.flow {
            src.collect {}
            emitAll(emptyFlow())
          }
        }

    private suspend fun kotlinx.coroutines.flow.FlowCollector<SpeechEvent>.emitAll(
      f: Flow<SpeechEvent>
    ) = f.collect { emit(it) }

    override fun close() {
      closed = true
    }
  }

  private class RecordingLauncher : LiveServiceLauncher {
    var started = 0
    var stopped = 0

    override fun startService() {
      started++
    }

    override fun stopService() {
      stopped++
    }
  }

  private class Rig(scope: TestScope) {
    val speech = RecordingSpeech()
    val launcher = RecordingLauncher()
    val c = RealLiveSessionController(FakeAudioSource(), speech, launcher, scope)
  }

  @Test
  fun startListensAndReportsLevel() = runTest {
    val r = Rig(this)
    r.c.start()
    assertEquals(ListenState.Listening, r.c.state.value)
    assertEquals(1, r.launcher.started)
    advanceTimeBy(150)
    assertTrue(r.c.audioLevel.value > 0f)
    r.c.stop()
  }

  @Test
  fun timerStopsWhilePaused() = runTest {
    val r = Rig(this)
    r.c.start()
    advanceTimeBy(3_001)
    assertEquals(3, r.c.elapsedSeconds.value)
    r.c.pause()
    advanceTimeBy(2_000)
    assertEquals(3, r.c.elapsedSeconds.value)
    r.c.resume()
    advanceTimeBy(1_001)
    assertEquals(4, r.c.elapsedSeconds.value)
    r.c.stop()
  }

  @Test
  fun pauseDropsFramesAndResumeRestoresThem() = runTest {
    val r = Rig(this)
    r.c.start()
    advanceTimeBy(1_001)
    r.c.pause()
    val frozen = r.speech.frames
    assertTrue(frozen > 0)
    advanceTimeBy(1_000)
    assertEquals(frozen, r.speech.frames)
    assertEquals(ListenState.Paused, r.c.state.value)
    assertEquals(0f, r.c.audioLevel.value)
    r.c.resume()
    advanceTimeBy(1_000)
    assertTrue(r.speech.frames > frozen)
    r.c.stop()
  }

  @Test
  fun stopResetsEverything() = runTest {
    val r = Rig(this)
    r.c.start()
    advanceTimeBy(2_001)
    r.c.stop()
    val after = r.speech.frames
    assertEquals(ListenState.Idle, r.c.state.value)
    assertEquals(0, r.c.elapsedSeconds.value)
    assertEquals(0f, r.c.audioLevel.value)
    assertTrue(r.speech.closed)
    assertEquals(1, r.launcher.stopped)
    advanceTimeBy(1_000)
    runCurrent()
    assertEquals(after, r.speech.frames)
  }

  @Test
  fun invalidTransitionsAreNoOps() = runTest {
    val r = Rig(this)
    r.c.pause()
    r.c.resume()
    assertEquals(ListenState.Idle, r.c.state.value)
    r.c.start()
    r.c.start()
    assertEquals(1, r.launcher.started)
    r.c.stop()
  }

  @Test
  fun audioFailureResetsToIdleWithoutCrashing() = runTest {
    val speech = RecordingSpeech()
    val launcher = RecordingLauncher()
    val failing =
      object : io.github.minhhoang2608.devcaption.data.audio.AudioSource {
        override fun frames(): Flow<ByteArray> =
          kotlinx.coroutines.flow.flow { throw IllegalStateException("mic init failed") }
      }
    val c = RealLiveSessionController(failing, speech, launcher, this)
    c.start()
    runCurrent()
    assertEquals(ListenState.Idle, c.state.value)
    assertEquals(0f, c.audioLevel.value)
    assertEquals(1, launcher.stopped)
    assertTrue(speech.closed)
    assertTrue(c.failure.value is IllegalStateException)
  }
}
