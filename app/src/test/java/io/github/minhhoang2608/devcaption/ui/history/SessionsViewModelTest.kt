package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repo = FakeSessionRepository()
  private val clock = Clock.fixed(Instant.ofEpochMilli(5_000), ZoneOffset.UTC)
  private lateinit var vm: SessionsViewModel

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = SessionsViewModel(repo, clock)
  }

  @AfterEach
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun stateCarriesTheClockTimeForTheDayLabels() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      advanceUntilIdle()
      assertEquals(5_000L, vm.state.value.nowMillis)
    }

  @Test
  fun queryIsShownBeforeItsResults() =
    runTest(dispatcher) {
      val slow =
        object : SessionRepository by repo {
          override fun sessions(query: String): Flow<List<SessionSummary>> =
            if (query.isEmpty()) repo.sessions(query) else flow { awaitCancellation() }
        }
      vm = SessionsViewModel(slow, clock)
      vm.state.launchIn(backgroundScope)
      advanceUntilIdle()
      vm.onQueryChange("re")
      advanceUntilIdle()
      assertEquals("re", vm.state.value.query)
      assertEquals(listOf(1L), vm.state.value.sessions.map { it.id })
    }

  @Test
  fun searchDiacriticFree() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      vm.onQueryChange("trien khai")
      advanceUntilIdle()
      assertEquals(listOf(1L), vm.state.value.sessions.map { it.id })
      vm.onQueryChange("zzz")
      advanceUntilIdle()
      assertEquals(emptyList<Long>(), vm.state.value.sessions.map { it.id })
    }

  @Test
  fun nothingSaved_onlyWithoutAnySession() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      assertFalse(vm.state.value.nothingSaved)
      vm.onQueryChange("zzz")
      runCurrent()
      assertEquals(emptyList<SessionSummary>(), vm.state.value.sessions)
      assertFalse(vm.state.value.nothingSaved)
      vm.onQueryChange("")
      repo.deleteSession(1)
      runCurrent()
      assertTrue(vm.state.value.nothingSaved)
    }

  @Test
  fun nothingSaved_isForgottenAfterTheScreenIsLeft() =
    runTest(dispatcher) {
      val empty = FakeSessionRepository.empty()
      vm = SessionsViewModel(empty, clock)
      val screen = vm.state.launchIn(backgroundScope)
      runCurrent()
      assertTrue(vm.state.value.nothingSaved)
      screen.cancel()
      advanceTimeBy(5_001)
      runCurrent()
      empty.startSession(1_000)
      // What the screen shows first when it opens again.
      assertFalse(vm.state.value.nothingSaved)
    }
}
