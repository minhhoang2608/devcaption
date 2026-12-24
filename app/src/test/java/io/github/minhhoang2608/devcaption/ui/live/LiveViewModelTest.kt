package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.data.fake.FakeMicPermission
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeReadinessChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.ReadinessInput
import io.github.minhhoang2608.devcaption.domain.ReadinessReason
import io.github.minhhoang2608.devcaption.domain.SessionRecorder
import io.github.minhhoang2608.devcaption.domain.SessionRecordingObserver
import io.github.minhhoang2608.devcaption.domain.SlidingWindowRateLimiter
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import io.github.minhhoang2608.devcaption.domain.virtualClock
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveViewModelTest {
  private class Spy(val delegate: LiveSessionController) : LiveSessionController by delegate {
    var starts = 0
    var stops = 0

    override fun stop() {
      stops++
      delegate.stop()
    }

    override fun start() {
      starts++
      delegate.start()
    }
  }

  private val dispatcher = StandardTestDispatcher()

  @Before fun setUp() = Dispatchers.setMain(dispatcher)

  @After fun tearDown() = Dispatchers.resetMain()

  private fun TestScope.vm(): Pair<LiveViewModel, Spy> {
    val spy = Spy(FakeLiveSessionController(backgroundScope))
    return LiveViewModel(spy, FakeSettingsRepository()) to spy
  }

  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)

  private fun TestScope.vmWithUsage(counter: FakeUsageCounter?): Pair<LiveViewModel, Spy> {
    val spy = Spy(FakeLiveSessionController(backgroundScope))
    return LiveViewModel(spy, FakeSettingsRepository(), usageCounter = counter, clock = clock) to
      spy
  }

  @Test
  fun captionItems_reachTheUiState() =
    runTest(dispatcher) {
      val items =
        MutableStateFlow<List<LiveCaptionItem>>(
          listOf(LiveCaptionItem.Hidden(speakerIndex = 1, connection = 2, firstCaptionId = 7))
        )
      val spy =
        object : LiveSessionController by FakeLiveSessionController(backgroundScope) {
          override val captionItems: StateFlow<List<LiveCaptionItem>> = items
        }
      val vm = LiveViewModel(spy, FakeSettingsRepository())
      backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
      runCurrent()
      assertEquals(items.value, vm.state.value.captionItems)
    }

  @Test
  fun remainingLlmCalls_loadedFromUsageCounter() =
    runTest(dispatcher) {
      val counter = FakeUsageCounter(1000)
      repeat(588) { counter.record(clock.instant()) }
      val (vm, _) = vmWithUsage(counter)
      runCurrent()
      assertEquals(412, vm.state.value.remainingLlmCalls)
    }

  @Test
  fun remainingLlmCalls_refreshesAfterNewCaption() =
    runTest(dispatcher) {
      val counter = FakeUsageCounter(1000)
      val (vm, _) = vmWithUsage(counter)
      runCurrent()
      vm.onStartStop(true)
      runCurrent()
      counter.record(clock.instant())
      advanceTimeBy(5100)
      runCurrent()
      assertTrue(vm.state.value.captions.isNotEmpty())
      assertEquals(999, vm.state.value.remainingLlmCalls)
    }

  @Test
  fun noUsageCounter_remainingIsNull() =
    runTest(dispatcher) {
      val (vm, _) = vmWithUsage(null)
      runCurrent()
      assertEquals(null, vm.state.value.remainingLlmCalls)
    }

  private fun fake(spy: Spy) = spy.delegate as FakeLiveSessionController

  @Test
  fun disconnect_setsReconnecting_keepsCaptionsAndElapsed() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      advanceTimeBy(5100)
      runCurrent()
      val captions = vm.state.value.captions
      val elapsed = vm.state.value.elapsedSeconds
      fake(spy).simulateDisconnect()
      runCurrent()
      assertTrue(vm.state.value.showReconnectBar)
      assertEquals(captions, vm.state.value.captions)
      assertEquals(elapsed, vm.state.value.elapsedSeconds)
    }

  @Test
  fun reconnected_clearsReconnecting_elapsedAndCaptionsUnchanged() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      advanceTimeBy(5100)
      runCurrent()
      fake(spy).simulateDisconnect()
      runCurrent()
      val captions = vm.state.value.captions
      val elapsed = vm.state.value.elapsedSeconds
      fake(spy).simulateReconnected()
      runCurrent()
      assertFalse(vm.state.value.showReconnectBar)
      assertEquals(captions, vm.state.value.captions)
      assertEquals(elapsed, vm.state.value.elapsedSeconds)
    }

  @Test
  fun onHiddenEdited_off_showsHiddenAndClearsTheMark() =
    runTest(dispatcher) {
      val shown = mutableListOf<Pair<Int, Int>>()
      val spy =
        object : LiveSessionController by FakeLiveSessionController(backgroundScope) {
          override fun showHidden(connection: Int, speakerIndex: Int) {
            shown += connection to speakerIndex
          }
        }
      val dir =
        InMemorySpeakerDirectory(SpeakerLabels("Người %d"), mapOf(1 to SpeakerInfo(isMe = true)))
      val vm = LiveViewModel(spy, FakeSettingsRepository(), dir)
      vm.onHiddenEdited(1, 3, "Sarah", false)
      assertEquals(listOf(3 to 1), shown)
      assertFalse(dir.isMe(1))
      assertEquals("Sarah", dir.displayName(1))
    }

  @Test
  fun onHiddenEdited_on_keepsTheMarkAndRenames() =
    runTest(dispatcher) {
      val shown = mutableListOf<Pair<Int, Int>>()
      val spy =
        object : LiveSessionController by FakeLiveSessionController(backgroundScope) {
          override fun showHidden(connection: Int, speakerIndex: Int) {
            shown += connection to speakerIndex
          }
        }
      val dir =
        InMemorySpeakerDirectory(SpeakerLabels("Người %d"), mapOf(1 to SpeakerInfo(isMe = true)))
      val vm = LiveViewModel(spy, FakeSettingsRepository(), dir)
      vm.onHiddenEdited(1, 3, "Sarah", true)
      assertTrue(shown.isEmpty())
      assertTrue(dir.isMe(1))
      assertEquals("Sarah", dir.displayName(1))
    }

  @Test
  fun onHiddenEdited_off_leavesOtherSpeakersMarkAlone() =
    runTest(dispatcher) {
      val spy = FakeLiveSessionController(backgroundScope)
      val dir =
        InMemorySpeakerDirectory(
          SpeakerLabels("Người %d"),
          mapOf(0 to SpeakerInfo(isMe = true), 1 to SpeakerInfo(isMe = true)),
        )
      val vm = LiveViewModel(spy, FakeSettingsRepository(), dir)
      vm.onHiddenEdited(1, 3, "", false)
      assertTrue(dir.isMe(0))
      assertFalse(dir.isMe(1))
    }

  @Test
  fun selfSpeaking_mapsToState_onlyWhileListening() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onSelfSpeaking(true)
      runCurrent()
      assertFalse(vm.state.value.selfSpeaking)
      vm.onStartStop(true)
      runCurrent()
      vm.onSelfSpeaking(true)
      runCurrent()
      assertTrue(vm.state.value.selfSpeaking)
      assertTrue(vm.state.value.showSelfSpeakingStatus)
      vm.onSelfSpeaking(false)
      runCurrent()
      assertFalse(vm.state.value.selfSpeaking)
      spy.delegate.pause()
      runCurrent()
      vm.onSelfSpeaking(true)
      runCurrent()
      assertFalse(vm.state.value.selfSpeaking)
      assertTrue(vm.state.value.showSelfSpeakingButton)
      assertFalse(vm.state.value.selfSpeakingEnabled)
    }

  @Test
  fun onResume_resumesAPausedSession_andIgnoresOtherStates() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onResume()
      runCurrent()
      assertEquals(ListenState.Idle, vm.state.value.listen)
      vm.onStartStop(true)
      runCurrent()
      vm.onResume()
      runCurrent()
      assertEquals(ListenState.Listening, vm.state.value.listen)
      spy.delegate.pause()
      runCurrent()
      assertEquals(ListenState.Paused, vm.state.value.listen)
      vm.onResume()
      runCurrent()
      assertEquals(ListenState.Listening, vm.state.value.listen)
    }

  @Test
  fun usingOffline_trueThenFalse_mapsToState() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      runCurrent()
      fake(spy).setUsingOffline(true)
      runCurrent()
      assertTrue(vm.state.value.showOfflineLabel)
      fake(spy).setUsingOffline(false)
      runCurrent()
      assertFalse(vm.state.value.showOfflineLabel)
    }

  @Test
  fun stopWhileReconnecting_callsStop_returnsIdle_noBar() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      runCurrent()
      fake(spy).simulateDisconnect()
      runCurrent()
      vm.onStartStop(true)
      runCurrent()
      assertEquals(1, spy.stops)
      assertEquals(ListenState.Idle, vm.state.value.listen)
      assertFalse(vm.state.value.showReconnectBar)
    }

  @Test
  fun secondDisconnectAttempt_staysReconnecting() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      runCurrent()
      fake(spy).simulateDisconnect()
      fake(spy).simulateDisconnect()
      runCurrent()
      assertTrue(vm.state.value.showReconnectBar)
    }

  @Test
  fun grantedTap_startsAndTimerCounts_thenStops() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      advanceTimeBy(3100)
      runCurrent()
      assertEquals(ListenState.Listening, vm.state.value.listen)
      assertEquals("00:03", vm.state.value.timerLabel)
      vm.onStartStop(true)
      runCurrent()
      assertEquals(ListenState.Idle, vm.state.value.listen)
      // Stopped: the timer keeps its value so the session can continue.
      assertEquals("00:03", vm.state.value.timerLabel)
      assertEquals(1, spy.starts)
    }

  @Test
  fun tapWithoutPermission_requestsIt_andDoesNotStart() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      vm.onStartStop(false)
      runCurrent()
      assertEquals(LiveEvent.RequestMicPermission, vm.events.first())
      assertEquals(0, spy.starts)
    }

  private fun TestScope.micVm(
    mic: FakeMicPermission,
    settings: FakeSettingsRepository = FakeSettingsRepository(),
  ): Pair<LiveViewModel, Spy> {
    val spy = Spy(FakeLiveSessionController(backgroundScope))
    return LiveViewModel(spy, settings, micPermission = mic) to spy
  }

  @Test
  fun denied_showsExplanation_neverStarts_andResumeGrantClearsIt() =
    runTest(dispatcher) {
      val mic = FakeMicPermission()
      val (vm, spy) = micVm(mic)
      vm.onPermissionResult(false)
      vm.onVisibilityChanged(true)
      runCurrent()
      assertTrue(vm.state.value.micDenied)
      assertEquals(0, spy.starts)
      // To the system settings and back without a grant: nothing changes.
      vm.onVisibilityChanged(false)
      vm.onVisibilityChanged(true)
      runCurrent()
      assertTrue(vm.state.value.micDenied)
      vm.onVisibilityChanged(false)
      mic.granted = true
      vm.onVisibilityChanged(true)
      runCurrent()
      assertFalse(vm.state.value.micDenied)
      assertEquals(0, spy.starts)
      assertEquals(ListenState.Idle, vm.state.value.listen)
    }

  @Test
  fun neverAsked_showsTheNormalScreen_untilTheAnswerIsNo() =
    runTest(dispatcher) {
      val (vm, _) = micVm(FakeMicPermission())
      vm.onVisibilityChanged(true)
      runCurrent()
      assertFalse(vm.state.value.micDenied)
      vm.onStartStop(false)
      runCurrent()
      assertEquals(LiveEvent.RequestMicPermission, vm.events.first())
      assertFalse(vm.state.value.micDenied)
      vm.onPermissionResult(false)
      runCurrent()
      assertTrue(vm.state.value.micDenied)
    }

  @Test
  fun denial_isRememberedAfterARestart_untilThePermissionIsGranted() =
    runTest(dispatcher) {
      val mic = FakeMicPermission()
      val settings = FakeSettingsRepository()
      micVm(mic, settings).first.onPermissionResult(false)
      runCurrent()
      val (restarted, _) = micVm(mic, settings)
      runCurrent()
      assertTrue(restarted.state.value.micDenied)
      mic.granted = true
      restarted.onVisibilityChanged(true)
      runCurrent()
      assertFalse(settings.settings.first().micDenied)
      // The grant was for one time only: the app asks again instead of explaining.
      mic.granted = false
      val (later, _) = micVm(mic, settings)
      runCurrent()
      assertFalse(later.state.value.micDenied)
    }

  @Test
  fun granted_starts() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      vm.onPermissionResult(true)
      runCurrent()
      assertEquals(ListenState.Listening, vm.state.value.listen)
      assertEquals(1, spy.starts)
    }

  private fun TestScope.idleVm(
    readiness: FakeReadinessChecker = FakeReadinessChecker(),
    sessions: FakeSessionRepository = FakeSessionRepository(),
    counter: FakeUsageCounter? = null,
    keySaves: MutableSharedFlow<KeyService> = MutableSharedFlow(),
  ): Pair<LiveViewModel, Spy> {
    val spy = Spy(FakeLiveSessionController(backgroundScope))
    return LiveViewModel(
      spy,
      FakeSettingsRepository(),
      usageCounter = counter,
      clock = clock,
      readiness = readiness,
      sessions = sessions,
      keySaves = keySaves,
    ) to spy
  }

  @Test
  fun readiness_isReadAgainWhenTheTabComesBackAndAfterASession() =
    runTest(dispatcher) {
      val checker = FakeReadinessChecker()
      val counter = FakeUsageCounter(1000)
      val (vm, _) = idleVm(checker, counter = counter)
      runCurrent()
      assertEquals(listOf(true, true, true), vm.state.value.readiness.map { it.ready })
      assertEquals(1000, vm.state.value.remainingLlmCalls)
      assertEquals(clock.millis(), vm.state.value.nowMillis)

      checker.input = ReadinessInput(micGranted = false)
      counter.record(clock.instant())
      runCurrent()
      assertTrue(vm.state.value.readiness[0].ready)
      vm.onVisibilityChanged(false)
      vm.onVisibilityChanged(true)
      runCurrent()
      assertEquals(ReadinessReason.MIC_PERMISSION_MISSING, vm.state.value.readiness[0].reason)
      assertEquals(999, vm.state.value.remainingLlmCalls)

      vm.onStartStop(true)
      runCurrent()
      checker.input = ReadinessInput(remainingCalls = 0)
      vm.onStartStop(true)
      runCurrent()
      assertEquals(ReadinessReason.DAILY_CAP_REACHED, vm.state.value.readiness[2].reason)
    }

  @Test
  fun latestSession_comesFromTheRepository() =
    runTest(dispatcher) {
      val sessions = FakeSessionRepository.empty()
      val (vm, _) = idleVm(sessions = sessions)
      runCurrent()
      assertEquals(null, vm.state.value.latestSession)
      val id = sessions.startSession(clock.millis())
      sessions.renameSession(id, "Sprint review API")
      runCurrent()
      assertEquals("Sprint review API", vm.state.value.latestSession?.title)
      sessions.deleteSession(id)
      runCurrent()
      assertEquals(null, vm.state.value.latestSession)
    }

  @Test
  fun continue_goesOnWithTheStoredSession_startBeginsANewOne() =
    runTest(dispatcher) {
      val (vm, spy) = idleVm()
      runCurrent()
      vm.onContinue(1, hasPermission = true)
      runCurrent()
      assertEquals(ListenState.Listening, vm.state.value.listen)
      assertEquals(1L, spy.continuedSessionId.value)
      assertEquals(0, spy.starts)
      vm.onStartStop(true)
      runCurrent()
      vm.onStartStop(true)
      runCurrent()
      assertEquals(null, spy.continuedSessionId.value)
      assertEquals(1, spy.starts)
    }

  @Test
  fun continueWithoutPermission_asksFirst_thenContinuesThatSession() =
    runTest(dispatcher) {
      val (vm, spy) = idleVm()
      runCurrent()
      vm.onContinue(1, hasPermission = false)
      runCurrent()
      assertEquals(LiveEvent.RequestMicPermission, vm.events.first())
      assertEquals(ListenState.Idle, vm.state.value.listen)
      vm.onPermissionResult(true)
      runCurrent()
      assertEquals(1L, spy.continuedSessionId.value)
      assertEquals(0, spy.starts)
    }

  /** The ViewModel together with the real recording, as in the app; nothing is stored yet. */
  private fun TestScope.recordingVm(repo: FakeSessionRepository): Pair<LiveViewModel, Spy> {
    val spy = Spy(FakeLiveSessionController(backgroundScope))
    val observer =
      SessionRecordingObserver(
        spy.state,
        spy::sessionCaptions,
        spy.sessionNumber,
        spy.continuedSessionId,
        repo,
        { SessionRecorder(repo, virtualClock()) { "Phiên mới" } },
        backgroundScope,
      )
    observer.start()
    val vm =
      LiveViewModel(
        spy,
        FakeSettingsRepository(),
        clock = clock,
        sessions = repo,
        savedSessions = observer.savedSessions,
      )
    runCurrent()
    return vm to spy
  }

  private fun TestScope.listenAndStop(vm: LiveViewModel, ms: Long) {
    vm.onStartStop(true)
    runCurrent()
    advanceTimeBy(ms)
    vm.onStartStop(true)
    runCurrent()
  }

  @Test
  fun stopWithCaptions_opensTheSavedSheet_withItsDurationAndSpeakers() =
    runTest(dispatcher) {
      val repo = FakeSessionRepository.empty()
      val (vm, _) = recordingVm(repo)
      assertFalse(vm.state.value.showSavedSession)
      listenAndStop(vm, 125_500)
      assertTrue(vm.state.value.showSavedSession)
      val saved = vm.state.value.savedSession!!
      assertEquals(125, saved.durationSec)
      assertEquals(2, saved.speakerCount)
      assertEquals("Phiên mới", saved.title)
    }

  @Test
  fun stopWithoutCaptions_showsNoSheet() =
    runTest(dispatcher) {
      val repo = FakeSessionRepository.empty()
      val (vm, _) = recordingVm(repo)
      listenAndStop(vm, 1_500)
      assertEquals(1, repo.sessions("").first().size)
      assertEquals(null, vm.state.value.savedSession)
    }

  @Test
  fun savedSheet_renamesTheStoredSession_andClosingKeepsIt() =
    runTest(dispatcher) {
      val repo = FakeSessionRepository.empty()
      val (vm, _) = recordingVm(repo)
      listenAndStop(vm, 5_500)
      val id = vm.state.value.savedSession!!.id
      vm.onRenameSession(id, "   ")
      runCurrent()
      assertEquals("Phiên mới", repo.session(id).first()!!.summary.title)
      vm.onRenameSession(id, " Họp API ")
      runCurrent()
      assertEquals("Họp API", vm.state.value.savedSession?.title)
      vm.onSavedSessionClosed()
      runCurrent()
      assertFalse(vm.state.value.showSavedSession)
      val stored = repo.session(id).first()!!
      assertEquals("Họp API", stored.summary.title)
      assertEquals(2, stored.segments.size)
      assertEquals("Họp API", vm.state.value.latestSession?.title)
    }

  @Test
  fun savedSheet_summaryFollowsTheRepository_andNothingWaitsForIt() =
    runTest(dispatcher) {
      val repo = FakeSessionRepository.empty()
      val (vm, spy) = recordingVm(repo)
      listenAndStop(vm, 5_500)
      val id = vm.state.value.savedSession!!.id
      repo.setSummaryPending(id)
      runCurrent()
      assertEquals(
        io.github.minhhoang2608.devcaption.domain.SummaryStatus.PENDING,
        vm.state.value.savedSummary?.status,
      )
      repo.saveSummary(id, "Tóm tắt")
      runCurrent()
      assertEquals("Tóm tắt", vm.state.value.savedSummary?.text)
      repo.setSummaryPending(id)
      runCurrent()
      vm.onContinue(id, hasPermission = true)
      runCurrent()
      assertEquals(id, spy.continuedSessionId.value)
      assertEquals(null, vm.state.value.savedSession)
    }

  @Test
  fun savedSheet_continue_closesIt_andGoesOnWithThatSession() =
    runTest(dispatcher) {
      val repo = FakeSessionRepository.empty()
      val (vm, spy) = recordingVm(repo)
      listenAndStop(vm, 5_500)
      val id = vm.state.value.savedSession!!.id
      vm.onContinue(id, hasPermission = true)
      runCurrent()
      assertEquals(id, spy.continuedSessionId.value)
      assertEquals(ListenState.Listening, vm.state.value.listen)
      assertEquals(null, vm.state.value.savedSession)
      vm.onStartStop(true)
      runCurrent()
      // The session has its earlier captions, so stopping shows it again.
      assertEquals(id, vm.state.value.savedSession?.id)
      assertEquals(1, repo.sessions("").first().size)
    }

  @Test
  fun newSession_neverBringsBackTheSheetOfTheOldOne() =
    runTest(dispatcher) {
      val saved = MutableSharedFlow<Long>()
      val spy = Spy(FakeLiveSessionController(backgroundScope))
      val vm =
        LiveViewModel(
          spy,
          FakeSettingsRepository(),
          clock = clock,
          sessions = FakeSessionRepository(),
          savedSessions = saved,
        )
      runCurrent()
      saved.emit(1)
      runCurrent()
      assertEquals(1L, vm.state.value.savedSession?.id)
      vm.onStartStop(true)
      runCurrent()
      // Reported late, when listening goes on already.
      saved.emit(1)
      runCurrent()
      vm.onStartStop(true)
      runCurrent()
      assertEquals(ListenState.Idle, vm.state.value.listen)
      assertEquals(null, vm.state.value.savedSession)
    }

  @Test
  fun noCredit_showsUntilTheScreenIsLeft_andAgainForTheNextSession() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      val error =
        SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit, true)
      repeat(2) {
        vm.onStartStop(true)
        runCurrent()
        assertFalse(vm.state.value.showNoCredit)
        // Hidden while still listening: the user has not seen the state yet.
        vm.onScreenHidden()
        fake(spy).failSpeech(error)
        runCurrent()
        assertTrue(vm.state.value.showNoCredit)
        vm.onScreenHidden()
        runCurrent()
        assertFalse(vm.state.value.showNoCredit)
        assertTrue(vm.state.value.showSpeechError)
      }
    }

  private val deepgramNoCredit =
    SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit)

  @Test
  fun speechRow_saysOutOfCredit_untilANewSessionStarts() =
    runTest(dispatcher) {
      val (vm, spy) = idleVm()
      runCurrent()
      fake(spy).failSpeech(deepgramNoCredit)
      runCurrent()
      val row = vm.state.value.readiness[1]
      assertFalse(row.ready)
      assertEquals(ReadinessReason.OUT_OF_CREDIT, row.reason)
      vm.onStartStop(true)
      runCurrent()
      assertTrue(vm.state.value.readiness[1].ready)
      assertEquals(null, vm.state.value.speechError)
    }

  @Test
  fun speechRow_staysOutOfCredit_afterACaiDatRoundTrip() =
    runTest(dispatcher) {
      val (vm, spy) = idleVm()
      runCurrent()
      fake(spy).failSpeech(deepgramNoCredit)
      runCurrent()
      vm.onVisibilityChanged(false)
      runCurrent()
      vm.onVisibilityChanged(true)
      runCurrent()
      val row = vm.state.value.readiness[1]
      assertFalse(row.ready)
      assertEquals(ReadinessReason.OUT_OF_CREDIT, row.reason)
      assertEquals(deepgramNoCredit, vm.state.value.speechError)
      vm.onStartStop(true)
      runCurrent()
      assertEquals(ListenState.Listening, vm.state.value.listen)
      assertEquals(null, vm.state.value.speechError)
      assertTrue(vm.state.value.readiness[1].ready)
    }

  @Test
  fun savingTheKey_clearsTheErrorAndTheRow_onlyForThatService() =
    runTest(dispatcher) {
      val saves = MutableSharedFlow<KeyService>()
      val (vm, spy) = idleVm(keySaves = saves)
      runCurrent()
      fake(spy).failSpeech(deepgramNoCredit)
      runCurrent()
      saves.emit(KeyService.OPENROUTER)
      runCurrent()
      assertEquals(ReadinessReason.OUT_OF_CREDIT, vm.state.value.readiness[1].reason)
      saves.emit(KeyService.DEEPGRAM)
      runCurrent()
      assertEquals(null, vm.state.value.speechError)
      assertTrue(vm.state.value.readiness[1].ready)
    }

  @Test
  fun speechError_isNotCoveredByTheSavedSheet() =
    runTest(dispatcher) {
      val (vm, spy) = recordingVm(FakeSessionRepository.empty())
      vm.onStartStop(true)
      advanceTimeBy(5_500)
      fake(spy)
        .failSpeech(
          SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit)
        )
      runCurrent()
      assertTrue(vm.state.value.showSpeechError)
      assertFalse(vm.state.value.showSavedSession)
    }

  @Test
  fun micRow_asksForThePermission_butNeverStartsListening() =
    runTest(dispatcher) {
      val checker = FakeReadinessChecker(ReadinessInput(micGranted = false))
      val (vm, spy) = idleVm(checker)
      runCurrent()
      vm.onFixMic()
      runCurrent()
      assertEquals(LiveEvent.RequestMicPermission, vm.events.first())
      checker.input = ReadinessInput()
      vm.onPermissionResult(true)
      runCurrent()
      assertEquals(ListenState.Idle, vm.state.value.listen)
      assertEquals(0, spy.starts)
      assertTrue(vm.state.value.readiness[0].ready)
      // The next tap on "Bắt đầu nghe" asks and starts as before.
      vm.onStartStop(false)
      vm.onPermissionResult(true)
      runCurrent()
      assertEquals(1, spy.starts)
    }

  @Test
  fun keepScreenOn_followsStateAndVisibility() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      assertFalse(vm.state.value.keepScreenOn)
      vm.onStartStop(true)
      runCurrent()
      assertTrue(vm.state.value.keepScreenOn)
      spy.pause()
      runCurrent()
      assertEquals(ListenState.Paused, vm.state.value.listen)
      assertTrue(vm.state.value.keepScreenOn)
      vm.onVisibilityChanged(false)
      runCurrent()
      assertFalse(vm.state.value.keepScreenOn)
    }

  @Test
  fun keepScreenOnTable() {
    for (l in ListenState.values()) for (v in listOf(true, false)) {
      assertEquals(v && l != ListenState.Idle, LiveUiState(listen = l, tabVisible = v).keepScreenOn)
    }
  }

  @Test
  fun state_carriesCaptionsAndSizes() =
    runTest(dispatcher) {
      val settings = FakeSettingsRepository()
      val spy = Spy(FakeLiveSessionController(backgroundScope))
      val vm = LiveViewModel(spy, settings)
      runCurrent()
      assertEquals(20, vm.state.value.captionSizeViSp)
      assertEquals(14, vm.state.value.captionSizeEnSp)
      settings.setCaptionSizeViSp(28)
      runCurrent()
      assertEquals(28, vm.state.value.captionSizeViSp)
      assertEquals(20, vm.state.value.captionSizeEnSp)
      assertTrue(vm.state.value.captions.isEmpty())
    }

  @Test
  fun formatElapsed_cases() {
    assertEquals("00:00", formatElapsed(0))
    assertEquals("00:59", formatElapsed(59))
    assertEquals("59:59", formatElapsed(3599))
    assertEquals("1:02:05", formatElapsed(3725))
  }

  @Test
  fun soniox_setsLabel_captionsUnchanged() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      advanceTimeBy(5100)
      runCurrent()
      assertFalse(vm.state.value.showSonioxLabel)
      val captions = vm.state.value.captions
      fake(spy).switchTo(ActiveSpeechEngine.SONIOX)
      runCurrent()
      assertEquals(ActiveSpeechEngine.SONIOX, vm.state.value.activeEngine)
      assertTrue(vm.state.value.showSonioxLabel)
      assertEquals(captions, vm.state.value.captions)
    }

  @Test
  fun speechError_stopsListening_hidesReconnect_andRestartClears() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      runCurrent()
      vm.onStartStop(true)
      advanceTimeBy(5100)
      runCurrent()
      val captions = vm.state.value.captions
      for (engine in ActiveSpeechEngine.values()) {
        for (cause in SpeechUnavailableCause.values()) {
          if (vm.state.value.listen == ListenState.Idle) vm.onStartStop(true)
          runCurrent()
          fake(spy).simulateDisconnect()
          val e = SpeechUnavailable(engine, cause)
          fake(spy).failSpeech(e)
          runCurrent()
          assertEquals(e, vm.state.value.speechError)
          assertEquals(ListenState.Idle, vm.state.value.listen)
          assertFalse(vm.state.value.showReconnectBar)
        }
      }
      assertTrue(captions.isNotEmpty())
      vm.onStartStop(true)
      runCurrent()
      assertEquals(ListenState.Listening, vm.state.value.listen)
      assertEquals(null, vm.state.value.speechError)
    }

  @Test
  fun onSpeakerEdited_updatesDirectory_andStateMirrorsIt() =
    runTest(dispatcher) {
      val dir =
        io.github.minhhoang2608.devcaption.domain.InMemorySpeakerDirectory(
          io.github.minhhoang2608.devcaption.domain.SpeakerLabels("Người %d")
        )
      val vm =
        LiveViewModel(FakeLiveSessionController(backgroundScope), FakeSettingsRepository(), dir)
      runCurrent()
      vm.onSpeakerEdited(1, "Sarah", true)
      runCurrent()
      assertEquals("Sarah", dir.displayName(1))
      assertTrue(dir.isMe(1))
      assertEquals("Sarah", vm.state.value.speakers[1]?.name)
      assertTrue(vm.state.value.speakers[1]?.isMe == true)
    }

  @Test
  fun levelChange_doesNotRebuildScreenState() =
    runTest(dispatcher) {
      val level = MutableStateFlow(0f)
      val controller =
        object : LiveSessionController by FakeLiveSessionController(backgroundScope) {
          override val audioLevel: StateFlow<Float> = level
        }
      val vm = LiveViewModel(controller, FakeSettingsRepository())
      runCurrent()
      val before = vm.state.value
      level.value = 0.7f
      runCurrent()
      assertSame(before, vm.state.value)
      assertEquals(0.7f, vm.audioLevel.value, 0.001f)
    }

  @Test
  fun llmCallsLeft_decrementsAndRefills() =
    runTest(dispatcher) {
      val vclock =
        object : Clock() {
          override fun getZone() = ZoneOffset.UTC

          override fun withZone(zone: java.time.ZoneId?) = this

          override fun instant(): Instant = Instant.ofEpochMilli(testScheduler.currentTime)
        }
      val limiter = SlidingWindowRateLimiter(18, java.time.Duration.ofSeconds(60), vclock)
      val spy = Spy(FakeLiveSessionController(backgroundScope))
      val vm = LiveViewModel(spy, FakeSettingsRepository(), clock = vclock, rateLimiter = limiter)
      runCurrent()
      assertEquals(18, vm.state.value.llmCallsLeft)
      limiter.tryAcquire()
      runCurrent()
      assertEquals(17, vm.state.value.llmCallsLeft)
      advanceTimeBy(60_001)
      runCurrent()
      assertEquals(18, vm.state.value.llmCallsLeft)
    }

  @Test
  fun llmCallsLeft_fakeLimiter_andNullWithoutLimiter() =
    runTest(dispatcher) {
      val fake = FakeRateLimiter()
      val spy = Spy(FakeLiveSessionController(backgroundScope))
      val vm = LiveViewModel(spy, FakeSettingsRepository(), rateLimiter = fake)
      runCurrent()
      assertEquals(18, vm.state.value.llmCallsLeft)
      fake.tryAcquire()
      runCurrent()
      assertEquals(17, vm.state.value.llmCallsLeft)
      fake.refill()
      runCurrent()
      assertEquals(18, vm.state.value.llmCallsLeft)
      val (plain, _) = vm()
      runCurrent()
      assertEquals(null, plain.state.value.llmCallsLeft)
    }

  @Test
  fun captionSize_writtenFromLive_clampsAndIsShared() =
    runTest(dispatcher) {
      val settings = FakeSettingsRepository()
      val spy = Spy(FakeLiveSessionController(backgroundScope))
      val vm = LiveViewModel(spy, settings)
      runCurrent()
      vm.onCaptionSize(26)
      runCurrent()
      assertEquals(26, settings.settings.first().captionSizeViSp)
      assertEquals(26, vm.state.value.captionTextSizeSp)
      settings.setCaptionSizeViSp(18)
      runCurrent()
      assertEquals(18, vm.state.value.captionTextSizeSp)
      vm.onCaptionSize(40)
      runCurrent()
      assertEquals(32, vm.state.value.captionTextSizeSp)
      vm.onCaptionSize(5)
      runCurrent()
      assertEquals(16, vm.state.value.captionTextSizeSp)
    }
}
