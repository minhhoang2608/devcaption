package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.data.fake.FakeNotificationPermission
import io.github.minhhoang2608.devcaption.data.fake.FakeNotificationPromptStore
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
class LiveViewModelNotificationTest {
  private val dispatcher = StandardTestDispatcher()

  @Before fun setUp() = Dispatchers.setMain(dispatcher)

  @After fun tearDown() = Dispatchers.resetMain()

  private class Launcher : LiveServiceLauncher {
    var reposts = 0

    override fun startService() = Unit

    override fun stopService() = Unit

    override fun repostNotification() {
      reposts++
    }
  }

  private class Env(
    val permission: FakeNotificationPermission,
    val store: FakeNotificationPromptStore,
    val launcher: Launcher,
    val controller: FakeLiveSessionController,
    val vm: LiveViewModel,
    val events: MutableList<LiveEvent>,
  ) {
    val banner: Boolean
      get() = vm.state.value.showNotificationBanner

    val asks: Int
      get() = events.count { it == LiveEvent.RequestNotificationPermission }
  }

  private fun TestScope.env(
    needsAsk: Boolean = true,
    granted: Boolean = false,
    store: FakeNotificationPromptStore = FakeNotificationPromptStore(),
    permission: FakeNotificationPermission = FakeNotificationPermission(needsAsk, granted),
  ): Env {
    val controller = FakeLiveSessionController(backgroundScope)
    val launcher = Launcher()
    val vm =
      LiveViewModel(
        controller,
        FakeSettingsRepository(),
        notificationPermission = permission,
        notificationPrompts = store,
        launcher = launcher,
      )
    val events = mutableListOf<LiveEvent>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      vm.events.collect { events += it }
    }
    runCurrent()
    return Env(permission, store, launcher, controller, vm, events)
  }

  private fun TestScope.startAndStop(e: Env) {
    e.vm.onStartStop(true)
    runCurrent()
  }

  private fun TestScope.stop(e: Env) {
    e.vm.onStartStop(true)
    runCurrent()
  }

  @Test
  fun mic_justGranted_listensThenAsksForNotifications() =
    runTest(dispatcher) {
      val e = env()
      e.vm.onStartStop(false)
      runCurrent()
      assertEquals(listOf<LiveEvent>(LiveEvent.RequestMicPermission), e.events)
      e.vm.onPermissionResult(true)
      runCurrent()
      assertEquals(ListenState.Listening, e.controller.state.value)
      assertEquals(1, e.asks)
    }

  @Test
  fun micGrantedEarlier_asksOnStartAndOnContinue() =
    runTest(dispatcher) {
      val e = env()
      startAndStop(e)
      assertEquals(ListenState.Listening, e.controller.state.value)
      assertEquals(1, e.asks)
      stop(e)
      e.vm.onContinue(1L, true)
      runCurrent()
      assertEquals(2, e.asks)
    }

  @Test
  fun granted_noEventNoBanner() =
    runTest(dispatcher) {
      val e = env(granted = true)
      startAndStop(e)
      assertEquals(0, e.asks)
      assertFalse(e.banner)
      assertEquals(ListenState.Listening, e.controller.state.value)
    }

  @Test
  fun below33_noEventNoBannerAndListens() =
    runTest(dispatcher) {
      val e = env(needsAsk = false, store = FakeNotificationPromptStore(refusedValue = true))
      startAndStop(e)
      assertEquals(0, e.asks)
      assertFalse(e.banner)
      assertEquals(ListenState.Listening, e.controller.state.value)
    }

  @Test
  fun allow_repostsNotificationOnce() =
    runTest(dispatcher) {
      val e = env()
      startAndStop(e)
      e.permission.granted = true
      e.vm.onNotificationPermissionResult(true)
      runCurrent()
      assertEquals(1, e.launcher.reposts)
      assertFalse(e.store.refusedValue)
    }

  @Test
  fun refuse_isRemembered_neverAskedAgain_noBannerInThatSession() =
    runTest(dispatcher) {
      val e = env()
      startAndStop(e)
      e.vm.onNotificationPermissionResult(false)
      runCurrent()
      assertTrue(e.store.refused())
      assertFalse(e.banner)
      assertEquals(ListenState.Listening, e.controller.state.value)
      stop(e)
      startAndStop(e)
      assertEquals(1, e.asks)
      assertTrue(e.banner)
    }

  @Test
  fun refusedBefore_startShowsBanner_closeHidesOnlyThisSession() =
    runTest(dispatcher) {
      val e = env(store = FakeNotificationPromptStore(refusedValue = true))
      assertFalse(e.banner)
      startAndStop(e)
      assertTrue(e.banner)
      e.vm.onNotificationBannerDismiss()
      runCurrent()
      assertFalse(e.banner)
      stop(e)
      startAndStop(e)
      assertTrue(e.banner)
      assertEquals(0, e.asks)
    }

  @Test
  fun bannerGoneWhenSessionEnds() =
    runTest(dispatcher) {
      val e = env(store = FakeNotificationPromptStore(refusedValue = true))
      startAndStop(e)
      stop(e)
      assertFalse(e.banner)
    }

  @Test
  fun neverRemind_persists() =
    runTest(dispatcher) {
      val store = FakeNotificationPromptStore(refusedValue = true)
      val e = env(store = store)
      startAndStop(e)
      e.vm.onNotificationNeverRemind()
      runCurrent()
      assertFalse(e.banner)
      assertTrue(store.neverRemind())
      val second = env(store = store)
      startAndStop(second)
      assertFalse(second.banner)
    }

  @Test
  fun resumeWithPermissionGranted_hidesBannerAndReposts() =
    runTest(dispatcher) {
      val e = env(store = FakeNotificationPromptStore(refusedValue = true))
      startAndStop(e)
      assertTrue(e.banner)
      e.vm.onVisibilityChanged(false)
      e.permission.granted = true
      e.vm.onVisibilityChanged(true)
      runCurrent()
      assertFalse(e.banner)
      assertEquals(1, e.launcher.reposts)
    }

  @Test
  fun resumeStillDenied_keepsBanner() =
    runTest(dispatcher) {
      val e = env(store = FakeNotificationPromptStore(refusedValue = true))
      startAndStop(e)
      e.vm.onVisibilityChanged(true)
      runCurrent()
      assertTrue(e.banner)
      assertEquals(0, e.launcher.reposts)
    }
}
