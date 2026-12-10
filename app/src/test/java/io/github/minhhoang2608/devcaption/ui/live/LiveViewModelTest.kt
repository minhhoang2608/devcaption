package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveViewModelTest {
  private class Spy(private val d: LiveSessionController) : LiveSessionController by d {
    var starts = 0

    override fun start() {
      starts++
      d.start()
    }
  }

  private val dispatcher = StandardTestDispatcher()

  @Before fun setUp() = Dispatchers.setMain(dispatcher)

  @After fun tearDown() = Dispatchers.resetMain()

  private fun TestScope.vm(): Pair<LiveViewModel, Spy> {
    val spy = Spy(FakeLiveSessionController(backgroundScope))
    return LiveViewModel(spy, FakeSettingsRepository()) to spy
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
      assertEquals("● 00:03", vm.state.value.timerLabel)
      vm.onStartStop(true)
      runCurrent()
      assertEquals(ListenState.Idle, vm.state.value.listen)
      assertEquals("00:00", vm.state.value.timerLabel)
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

  @Test
  fun denied_showsExplanation_neverStarts_andResumeGrantClearsIt() =
    runTest(dispatcher) {
      val (vm, spy) = vm()
      vm.onPermissionResult(false)
      runCurrent()
      assertTrue(vm.state.value.micDenied)
      assertEquals(0, spy.starts)
      vm.onPermissionChecked(true)
      runCurrent()
      assertFalse(vm.state.value.micDenied)
      assertEquals(0, spy.starts)
      assertEquals(ListenState.Idle, vm.state.value.listen)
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
}
