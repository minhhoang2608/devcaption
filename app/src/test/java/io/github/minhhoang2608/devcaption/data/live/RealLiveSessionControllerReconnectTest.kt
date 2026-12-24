package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSentence
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSource
import io.github.minhhoang2608.devcaption.domain.LiveTranslation
import io.github.minhhoang2608.devcaption.domain.SessionRecorder
import io.github.minhhoang2608.devcaption.domain.SessionRecordingObserver
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealLiveSessionControllerReconnectTest {
  private val base = Instant.parse("2026-01-01T10:00:00Z")

  private class NoopLauncher : LiveServiceLauncher {
    override fun startService() = Unit

    override fun stopService() = Unit
  }

  private class Rig(
    scope: TestScope,
    factory: () -> SpeechEngine,
    base: Instant,
    val usage: FakeUsageCounter = FakeUsageCounter(),
    val settings: FakeSettingsRepository = FakeSettingsRepository(),
    val translate: FakeLiveTranslator = FakeLiveTranslator(),
  ) {
    val clock =
      object : Clock() {
        override fun getZone() = ZoneOffset.UTC

        override fun withZone(zone: java.time.ZoneId?) = this

        override fun instant(): Instant = base.plusMillis(scope.testScheduler.currentTime)
      }
    val c =
      RealLiveSessionController(
        FakeAudioSource(),
        factory,
        translate,
        FakeRateLimiter(),
        NoopLauncher(),
        scope,
        usage,
        clock,
        settings,
        { scope.testScheduler.currentTime },
      )
  }

  private fun TestScope.rig(
    factory: () -> SpeechEngine = FakeSpeechEngine.droppingOnce(),
    usage: FakeUsageCounter = FakeUsageCounter(),
    translate: FakeLiveTranslator = FakeLiveTranslator(),
  ) = Rig(this, factory, base, usage, translate = translate)

  @Test
  fun markedSpeakerIsVisibleAgainAfterReconnect() = runTest {
    val dir =
      io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory(
        io.github.minhhoang2608.devcaption.domain.SpeakerLabels("Người %d")
      )
    val c =
      RealLiveSessionController(
        FakeAudioSource(),
        FakeSpeechEngine.droppingOnce(
          listOf(FakeSpeechEngine.Step(1_000, SpeechEvent.Final("After the drop.", 0)))
        ),
        FakeLiveTranslator(),
        FakeRateLimiter(),
        NoopLauncher(),
        this,
        FakeUsageCounter(),
        Clock.fixed(base, ZoneOffset.UTC),
        FakeSettingsRepository(),
        { testScheduler.currentTime },
        speakers = dir,
      )
    c.start()
    runCurrent()
    dir.setMe(0, true)
    advanceTimeBy(400)
    runCurrent()
    assertTrue(c.captions.value.isEmpty()) // "Before the drop." is hidden
    advanceTimeBy(4_000)
    runCurrent()
    assertEquals(listOf("After the drop."), c.captions.value.map { it.english })
    assertFalse(dir.isMe(0))
    c.stop()
  }

  @Test
  fun captionsTimerAndSessionSurviveReconnect() = runTest {
    val r = rig()
    val repo = FakeSessionRepository.empty()
    val states = mutableListOf<ListenState>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      r.c.state.collect { states += it }
    }
    SessionRecordingObserver(
        r.c.state,
        r.c::sessionCaptions,
        r.c.sessionNumber,
        r.c.continuedSessionId,
        repo,
        { SessionRecorder(repo, r.clock) { "Phiên $it" } },
        backgroundScope,
      )
      .start()
    r.c.start()
    advanceTimeBy(700)
    runCurrent()
    assertEquals(ConnectionState.Reconnecting(1), r.c.connection.value)
    val idBefore = repo.sessions("").first().single().id
    assertEquals(listOf("Before the drop."), r.c.captions.value.map { it.english })
    advanceTimeBy(300)
    val during = r.c.elapsedSeconds.value
    advanceTimeBy(1_000)
    assertTrue(r.c.elapsedSeconds.value > during)
    advanceTimeBy(2_000)
    runCurrent()
    assertEquals(ListenState.Listening, r.c.state.value)
    assertTrue(r.c.captions.value.size > 1)
    assertEquals("Before the drop.", r.c.captions.value.first().english)
    assertTrue(r.c.elapsedSeconds.value >= 3)
    assertEquals(ConnectionState.Connected, r.c.connection.value)
    assertEquals(idBefore, repo.sessions("").first().single().id)
    val idle = states.indexOf(ListenState.Idle)
    assertFalse(
      states.drop(idle + 1).contains(ListenState.Idle),
      "no Idle after the first Listening",
    )
    r.c.stop()
  }

  @Test
  fun connectionIsReconnectingDuringBackoffThenConnected() = runTest {
    val r = rig()
    r.c.start()
    advanceTimeBy(700)
    assertEquals(ConnectionState.Reconnecting(1), r.c.connection.value)
    advanceTimeBy(1_000)
    advanceTimeBy(1_100)
    runCurrent()
    assertEquals(ConnectionState.Connected, r.c.connection.value)
    r.c.stop()
  }

  @Test
  fun dailyCapReachedSetsUsingOffline() = runTest {
    val usage = FakeUsageCounter(dailyCap = 1)
    usage.record(base)
    val r = rig(usage = usage)
    r.c.start()
    runCurrent()
    assertTrue(r.c.usingOffline.value)
    r.c.stop()
  }

  @Test
  fun capReachedMidSessionUpdatesLive() = runTest {
    val usage = FakeUsageCounter(dailyCap = 1)
    val r = rig(usage = usage)
    r.c.start()
    runCurrent()
    assertFalse(r.c.usingOffline.value)
    usage.record(base)
    advanceTimeBy(5_100)
    assertTrue(r.c.usingOffline.value)
    r.c.stop()
  }

  @Test
  fun offlineOnlySetsUsingOffline() = runTest {
    val r = rig()
    r.c.start()
    runCurrent()
    r.settings.setOfflineOnly(true)
    runCurrent()
    assertTrue(r.c.usingOffline.value)
    r.settings.setOfflineOnly(false)
    runCurrent()
    assertFalse(r.c.usingOffline.value)
    r.c.stop()
  }

  @Test
  fun neitherConditionIsFalse() = runTest {
    val r = rig()
    r.c.start()
    advanceTimeBy(2_000)
    assertFalse(r.c.usingOffline.value)
    r.c.stop()
  }

  @Test
  fun offlineFinalSetsUsingOfflineUntilOnlineAgain() = runTest {
    val translate = FakeLiveTranslator()
    translate.enqueue(LiveTranslation(listOf(LiveSentence("First one.", null)), LiveSource.Offline))
    val script =
      listOf(
        FakeSpeechEngine.Step(100, SpeechEvent.Final("First one.", 0)),
        // Each card is its own request: the second card comes later so the first stays newest.
        FakeSpeechEngine.Step(3_000, SpeechEvent.Final("Second one.", 1)),
        FakeSpeechEngine.Step(10_000, SpeechEvent.Interim("Still talking")),
      )
    val r = rig(factory = { FakeSpeechEngine(script) }, translate = translate)
    r.c.start()
    advanceTimeBy(250)
    runCurrent()
    assertTrue(r.c.usingOffline.value)
    advanceTimeBy(3_100)
    runCurrent()
    assertFalse(r.c.usingOffline.value)
    r.c.stop()
  }

  @Test
  fun stopDuringReconnectingCancelsAttempts() = runTest {
    var calls = 0
    val inner = FakeSpeechEngine.droppingOnce()
    val r =
      rig(
        factory = {
          calls++
          inner()
        }
      )
    r.c.start()
    advanceTimeBy(700)
    assertEquals(ConnectionState.Reconnecting(1), r.c.connection.value)
    val before = calls
    r.c.stop()
    advanceTimeBy(30_000)
    runCurrent()
    assertEquals(before, calls)
    assertEquals(ListenState.Idle, r.c.state.value)
    assertEquals(ConnectionState.Connected, r.c.connection.value)
    r.c.start()
    advanceTimeBy(1_200)
    runCurrent()
    assertEquals(ListenState.Listening, r.c.state.value)
    assertTrue(calls > before)
    r.c.stop()
  }
}
