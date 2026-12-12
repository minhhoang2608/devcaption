package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSentence
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSource
import io.github.minhhoang2608.devcaption.domain.LiveTranslation
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.onEach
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
class RealLiveSessionControllerTest {
  private class RecordingSpeech : SpeechEngine {
    var frames = 0
    var closed = false
    var keepAlives = 0
    var sessions = 0

    override fun keepAlive() {
      keepAlives++
    }

    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> =
      audio
        .also { sessions++ }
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

  private class RecordingUsage(private val inner: FakeUsageCounter = FakeUsageCounter()) :
    UsageCounter by inner {
    val calls = mutableListOf<Int>()

    override suspend fun recordDeepgramSeconds(now: Instant, seconds: Int) {
      calls += seconds
      inner.recordDeepgramSeconds(now, seconds)
    }
  }

  private fun TestScope.clockAt(base: Instant): Clock =
    object : Clock() {
      override fun getZone() = ZoneOffset.UTC

      override fun withZone(zone: java.time.ZoneId?) = this

      override fun instant(): Instant = base.plusMillis(testScheduler.currentTime)
    }

  private val base = Instant.parse("2026-01-01T10:00:00Z")

  private class Rig(scope: TestScope, clock: Clock, val usage: UsageCounter = RecordingUsage()) {
    val speech = RecordingSpeech()
    val launcher = RecordingLauncher()
    val c =
      RealLiveSessionController(
        FakeAudioSource(),
        { speech },
        FakeLiveTranslator(),
        FakeRateLimiter(),
        launcher,
        scope,
        usage,
        clock,
        FakeSettingsRepository(),
        { scope.testScheduler.currentTime },
      )
  }

  private fun TestScope.rig(at: Instant = base, usage: UsageCounter = RecordingUsage()) =
    Rig(this, clockAt(at), usage)

  private suspend fun UsageCounter.total(at: Instant = base) =
    lastDays(at.plusSeconds(86_400), 3).sumOf { it.deepgramSeconds }

  @Test
  fun startListensAndReportsLevel() = runTest {
    val r = rig()
    r.c.start()
    assertEquals(ListenState.Listening, r.c.state.value)
    assertEquals(1, r.launcher.started)
    advanceTimeBy(150)
    assertTrue(r.c.audioLevel.value > 0f)
    r.c.stop()
  }

  @Test
  fun timerStopsWhilePaused() = runTest {
    val r = rig()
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
  fun elapsedAdvancesWithFakeEnginesUntilStop() = runTest {
    val r = rig()
    r.c.start()
    advanceTimeBy(2_500)
    assertEquals(2, r.c.elapsedSeconds.value)
    assertEquals(ListenState.Listening, r.c.state.value)
    r.c.stop()
    // The timer keeps its value: the next start continues the session.
    assertEquals(2, r.c.elapsedSeconds.value)
    assertEquals(ListenState.Idle, r.c.state.value)
    advanceTimeBy(3_000)
    assertEquals(2, r.c.elapsedSeconds.value)
    r.c.start()
    advanceTimeBy(1_100)
    assertEquals(3, r.c.elapsedSeconds.value)
    r.c.stop()
    r.c.newSession()
    assertEquals(0, r.c.elapsedSeconds.value)
  }

  @Test
  fun pauseDropsFramesAndResumeRestoresThem() = runTest {
    val r = rig()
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
    val r = rig()
    r.c.start()
    advanceTimeBy(2_001)
    r.c.stop()
    val after = r.speech.frames
    assertEquals(ListenState.Idle, r.c.state.value)
    assertEquals(2, r.c.elapsedSeconds.value)
    assertEquals(0f, r.c.audioLevel.value)
    assertTrue(r.speech.closed)
    assertEquals(1, r.launcher.stopped)
    advanceTimeBy(1_000)
    runCurrent()
    assertEquals(after, r.speech.frames)
  }

  @Test
  fun invalidTransitionsAreNoOps() = runTest {
    val r = rig()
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
    val c =
      RealLiveSessionController(
        failing,
        { speech },
        FakeLiveTranslator(),
        FakeRateLimiter(),
        launcher,
        this,
        FakeUsageCounter(),
        clockAt(base),
        FakeSettingsRepository(),
        { testScheduler.currentTime },
      )
    c.start()
    runCurrent()
    assertEquals(ListenState.Idle, c.state.value)
    assertEquals(0f, c.audioLevel.value)
    assertEquals(1, launcher.stopped)
    assertTrue(speech.closed)
    assertTrue(c.failure.value is IllegalStateException)
  }

  @Test
  fun selfSpeakingWithholdsFrames() = runTest {
    val r = rig()
    r.c.start()
    advanceTimeBy(500)
    assertTrue(r.speech.frames > 0)
    r.c.setSelfSpeaking(true)
    assertTrue(r.c.selfSpeaking.value)
    val held = r.speech.frames
    advanceTimeBy(3_000)
    assertEquals(held, r.speech.frames)
    assertEquals(0f, r.c.audioLevel.value)
    r.c.stop()
  }

  @Test
  fun releaseResumesSameSession() = runTest {
    val r = rig()
    r.c.start()
    advanceTimeBy(1_000)
    r.c.setSelfSpeaking(true)
    advanceTimeBy(3_000)
    val held = r.speech.frames
    r.c.setSelfSpeaking(false)
    advanceTimeBy(1_001)
    assertTrue(r.speech.frames > held)
    assertEquals(5, r.c.elapsedSeconds.value)
    assertEquals(1, r.launcher.started)
    assertEquals(1, r.speech.sessions)
    assertFalse(r.speech.closed)
    r.c.stop()
  }

  @Test
  fun holdingThirtySecondsKeepsAlive() = runTest {
    val r = rig()
    r.c.start()
    advanceTimeBy(100)
    r.c.setSelfSpeaking(true)
    advanceTimeBy(30_001)
    assertTrue(r.speech.keepAlives >= 5)
    assertEquals(0, r.launcher.stopped)
    assertFalse(r.speech.closed)
    assertEquals(ListenState.Listening, r.c.state.value)
    r.c.setSelfSpeaking(false)
    val n = r.speech.keepAlives
    advanceTimeBy(20_000)
    assertEquals(n, r.speech.keepAlives)
    r.c.stop()
  }

  @Test
  fun selfSpeakingIgnoredWhenIdleOrPaused() = runTest {
    val r = rig()
    r.c.setSelfSpeaking(true)
    assertFalse(r.c.selfSpeaking.value)
    r.c.start()
    r.c.pause()
    r.c.setSelfSpeaking(true)
    assertFalse(r.c.selfSpeaking.value)
    assertEquals(ListenState.Paused, r.c.state.value)
    r.c.stop()
  }

  @Test
  fun stopAndPauseResetSelfSpeaking() = runTest {
    val r = rig()
    r.c.start()
    r.c.setSelfSpeaking(true)
    r.c.pause()
    assertFalse(r.c.selfSpeaking.value)
    r.c.resume()
    r.c.setSelfSpeaking(true)
    r.c.stop()
    assertFalse(r.c.selfSpeaking.value)
    val n = r.speech.keepAlives
    advanceTimeBy(20_000)
    assertEquals(n, r.speech.keepAlives)
  }

  @Test
  fun ninetySecondsThenStopRecordsNinety() = runTest {
    val u = RecordingUsage()
    val r = rig(usage = u)
    r.c.start()
    advanceTimeBy(90_001)
    r.c.stop()
    runCurrent()
    assertEquals(90, u.total())
    assertEquals(listOf(60, 30), u.calls)
  }

  @Test
  fun flushesEverySixtySecondsWhileListening() = runTest {
    val u = RecordingUsage()
    val r = rig(usage = u)
    r.c.start()
    advanceTimeBy(60_001)
    assertEquals(60, u.total())
    advanceTimeBy(65_000)
    assertEquals(120, u.total())
    r.c.stop()
  }

  @Test
  fun pausedTimeIsNotCounted() = runTest {
    val u = RecordingUsage()
    val r = rig(usage = u)
    r.c.start()
    advanceTimeBy(30_001)
    r.c.pause()
    advanceTimeBy(20_000)
    r.c.resume()
    advanceTimeBy(30_001)
    r.c.stop()
    runCurrent()
    assertEquals(60, u.total())
  }

  @Test
  fun pauseThenStopDoesNotDoubleCount() = runTest {
    val u = RecordingUsage()
    val r = rig(usage = u)
    r.c.start()
    advanceTimeBy(30_001)
    r.c.pause()
    runCurrent()
    r.c.stop()
    runCurrent()
    assertEquals(30, u.total())
    assertEquals(listOf(30), u.calls)
  }

  @Test
  fun sessionCrossingMidnightSplitsByUtcDay() = runTest {
    val start = Instant.parse("2026-01-01T23:59:29Z")
    val u = RecordingUsage()
    val r = rig(start, u)
    r.c.start()
    advanceTimeBy(90_001)
    r.c.stop()
    runCurrent()
    val days = u.lastDays(start.plusSeconds(86_400), 2)
    assertEquals(listOf(30, 60), days.map { it.deepgramSeconds })
  }

  @Test
  fun stopWithoutListeningRecordsNothing() = runTest {
    val u = RecordingUsage()
    val r = rig(usage = u)
    r.c.stop()
    r.c.start()
    r.c.stop()
    runCurrent()
    assertTrue(u.calls.isEmpty())
  }

  @Test
  fun storageFailureDoesNotCrashSession() = runTest {
    val failing =
      object : UsageCounter by FakeUsageCounter() {
        override suspend fun recordDeepgramSeconds(now: Instant, seconds: Int) {
          throw IllegalStateException("disk full")
        }
      }
    val r = rig(usage = failing)
    r.c.start()
    advanceTimeBy(61_000)
    assertEquals(ListenState.Listening, r.c.state.value)
    r.c.stop()
    runCurrent()
    assertEquals(ListenState.Idle, r.c.state.value)
  }

  private fun TestScope.scripted() =
    RealLiveSessionController(
      FakeAudioSource(),
      { FakeSpeechEngine() },
      FakeLiveTranslator(
        mapOf(
          "Can we move the release to Thursday?" to
            "Chúng ta có thể dời ngày release sang thứ Năm không?"
        )
      ),
      FakeRateLimiter(),
      RecordingLauncher(),
      this,
      FakeUsageCounter(),
      clockAt(base),
      FakeSettingsRepository(),
      { testScheduler.currentTime },
    )

  @Test
  fun captionsFollowFakeScript_interimThenTranslatedFinal() = runTest {
    val c = scripted()
    c.start()
    advanceTimeBy(1_100)
    runCurrent()
    assertEquals(1, c.captions.value.size)
    assertEquals("Can we move the release", c.captions.value[0].english)
    advanceTimeBy(6_100)
    runCurrent()
    val first = c.captions.value[0]
    assertEquals("Can we move the release to Thursday?", first.english)
    assertEquals("Chúng ta có thể dời ngày release sang thứ Năm không?", first.vietnamese)
    assertEquals(CaptionSource.Online, first.source)
    c.stop()
  }

  @Test
  fun captionsClearedOnlyByNewSession() = runTest {
    val c = scripted()
    c.start()
    advanceTimeBy(1_100)
    runCurrent()
    c.stop()
    assertEquals(1, c.captions.value.size)
    assertEquals(1, c.sessionNumber.value)
    c.start()
    assertEquals(1, c.captions.value.size)
    assertEquals(1, c.sessionNumber.value)
    c.stop()
    c.newSession()
    assertTrue(c.captions.value.isEmpty())
    assertTrue(c.allCaptions.value.isEmpty())
    c.start()
    assertEquals(2, c.sessionNumber.value)
    c.stop()
  }

  @Test
  fun newSessionIsIgnoredWhileListening() = runTest {
    val c = scripted()
    c.start()
    advanceTimeBy(1_100)
    runCurrent()
    c.newSession()
    assertEquals(1, c.captions.value.size)
    c.stop()
  }

  @Test
  fun speakerNumberingRestartsOnNextStart() = runTest {
    val rounds =
      ArrayDeque(listOf(SpeechEvent.Final("From A.", 1), SpeechEvent.Final("From B.", 0)))
    val oneFinalPerSession =
      object : SpeechEngine {
        override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> =
          kotlinx.coroutines.flow.flow {
            emit(rounds.removeFirst())
            audio.collect {}
          }

        override fun keepAlive() = Unit

        override fun close() = Unit
      }
    val c =
      RealLiveSessionController(
        FakeAudioSource(),
        { oneFinalPerSession },
        FakeLiveTranslator(),
        FakeRateLimiter(),
        RecordingLauncher(),
        this,
        FakeUsageCounter(),
        clockAt(base),
        FakeSettingsRepository(),
        { testScheduler.currentTime },
      )
    c.start()
    runCurrent()
    assertEquals(listOf("From A."), c.captions.value.map { it.english })
    assertEquals(1, c.captions.value.single().speakerIndex)
    c.stop()
    c.newSession()
    c.start()
    assertTrue(c.captions.value.isEmpty())
    runCurrent()
    val b = c.captions.value.single()
    assertEquals("From B.", b.english)
    assertEquals(0, b.speakerIndex)
    assertEquals("Người 1", SpeakerLabels("Người %d").label(b.speakerIndex))
    c.stop()
  }

  @Test
  fun startAfterStopContinuesTheSession() = runTest {
    val rounds =
      ArrayDeque(listOf(SpeechEvent.Final("From A.", 1), SpeechEvent.Final("From B.", 0)))
    val oneFinalPerRun =
      object : SpeechEngine {
        override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> =
          kotlinx.coroutines.flow.flow {
            emit(rounds.removeFirst())
            audio.collect {}
          }

        override fun keepAlive() = Unit

        override fun close() = Unit
      }
    val dir =
      io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory(SpeakerLabels("Người %d"))
    val c =
      RealLiveSessionController(
        FakeAudioSource(),
        { oneFinalPerRun },
        FakeLiveTranslator(mapOf("From A." to "Từ A.", "From B." to "Từ B.")),
        FakeRateLimiter(),
        RecordingLauncher(),
        this,
        FakeUsageCounter(),
        clockAt(base),
        FakeSettingsRepository(),
        { testScheduler.currentTime },
        speakers = dir,
      )
    c.start()
    runCurrent()
    dir.rename(1, "Sarah")
    advanceTimeBy(2_100)
    c.stop()
    runCurrent()
    c.start()
    advanceTimeBy(1_100)
    runCurrent()
    assertEquals(listOf("From A.", "From B."), c.captions.value.map { it.english })
    assertEquals(listOf("Từ A.", "Từ B."), c.captions.value.map { it.vietnamese })
    assertEquals(2, c.captions.value.map { it.id }.distinct().size)
    assertEquals(listOf("From A.", "From B."), c.allCaptions.value.map { it.english })
    assertEquals("Sarah", dir.displayName(1))
    assertEquals(3, c.elapsedSeconds.value)
    assertEquals(1, c.sessionNumber.value)
    c.stop()
  }

  private class FinalsSpeech(private val finals: List<SpeechEvent.Final>) : SpeechEngine {
    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> =
      kotlinx.coroutines.flow.flow {
        kotlinx.coroutines.delay(1_000)
        finals.forEach { emit(it) }
        audio.collect {}
      }

    override fun close() {}
  }

  private fun TestScope.speakerRig(
    dir: io.github.minhhoang2608.devcaption.domain.SpeakerDirectory,
    finals: List<SpeechEvent.Final> = emptyList(),
  ) =
    RealLiveSessionController(
      FakeAudioSource(),
      { FinalsSpeech(finals) },
      FakeLiveTranslator(),
      FakeRateLimiter(),
      RecordingLauncher(),
      this,
      RecordingUsage(),
      clockAt(base),
      FakeSettingsRepository(),
      { testScheduler.currentTime },
      speakers = dir,
    )

  @Test
  fun startResetsSpeakerDirectory() = runTest {
    val dir =
      io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory(
        io.github.minhhoang2608.devcaption.domain.SpeakerLabels("Người %d")
      )
    val c = speakerRig(dir)
    dir.rename(0, "Sarah")
    dir.setMe(1, true)
    c.start()
    runCurrent()
    assertTrue(dir.speakers.value.isEmpty())
    dir.rename(0, "Sarah")
    c.stop()
    runCurrent()
    // Continuing the session keeps the names; a new session starts with an empty directory.
    c.start()
    runCurrent()
    assertEquals("Sarah", dir.displayName(0))
    c.stop()
    c.newSession()
    c.start()
    runCurrent()
    assertTrue(dir.speakers.value.isEmpty())
    assertEquals("Người 1", dir.displayName(0))
    assertFalse(dir.isMe(1))
    c.stop()
  }

  @Test
  fun allCaptionsIncludesMeCaptionsWhileCaptionsDoesNot() = runTest {
    val dir =
      io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory(
        io.github.minhhoang2608.devcaption.domain.SpeakerLabels("Người %d")
      )
    val c = speakerRig(dir, listOf(SpeechEvent.Final("Mine.", 0), SpeechEvent.Final("Theirs.", 1)))
    c.start()
    runCurrent()
    // start() resets the directory, so "Tôi" is set after the session began.
    dir.setMe(0, true)
    advanceTimeBy(1_500)
    runCurrent()
    assertEquals(2, c.allCaptions.value.size)
    assertEquals(listOf(1), c.captions.value.map { it.speakerIndex })
    c.stop()
  }

  @Test
  fun offlineReasonFollowsTheNewestTranslatedCaption() = runTest {
    val translator = FakeLiveTranslator()
    translator.enqueue(
      LiveTranslation(
        listOf(LiveSentence("One.", "Một.")),
        LiveSource.Offline,
        warning = LiveWarning.Timeout,
      )
    )
    val speech =
      object : SpeechEngine {
        override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> =
          kotlinx.coroutines.flow.flow {
            kotlinx.coroutines.delay(1_000)
            emit(SpeechEvent.Final("One.", 0))
            kotlinx.coroutines.delay(4_000)
            emit(SpeechEvent.Final("Two.", 0))
            audio.collect {}
          }

        override fun close() {}
      }
    val c =
      RealLiveSessionController(
        FakeAudioSource(),
        { speech },
        translator,
        FakeRateLimiter(),
        RecordingLauncher(),
        this,
        FakeUsageCounter(),
        clockAt(base),
        FakeSettingsRepository(),
        { testScheduler.currentTime },
      )
    c.start()
    advanceTimeBy(1_500)
    runCurrent()
    assertEquals(LiveWarning.Timeout, c.captions.value.single().offlineReason)
    assertTrue(c.usingOffline.value)
    assertEquals(LiveWarning.Timeout, c.offlineReason.value)
    advanceTimeBy(4_000)
    runCurrent()
    assertEquals(listOf("Một.", "vi:Two."), c.captions.value.map { it.vietnamese })
    assertFalse(c.usingOffline.value)
    assertNull(c.offlineReason.value)
    c.stop()
  }
}
