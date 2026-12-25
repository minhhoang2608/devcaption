package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionDeletion
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repo = FakeSessionRepository()
  private val clock = Clock.fixed(Instant.ofEpochMilli(5_000), ZoneOffset.UTC)
  private val recording = MutableStateFlow<Long?>(null)
  private lateinit var vm: SessionsViewModel

  private fun viewModel(repository: SessionRepository = repo) =
    SessionsViewModel(
      repository,
      clock,
      SessionDeletion(repository, recording, 5_000, CoroutineScope(dispatcher)),
      recording,
      undoMillis = 5_000,
    )

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = viewModel()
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
      vm = viewModel(slow)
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
      vm = viewModel(empty)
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

  @Test
  fun delete_hidesTheSessionAndShowsTheBar_thenCommitsAfterTheUndoTime() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      runCurrent()
      vm.onDelete(1)
      runCurrent()
      assertEquals(emptyList<Long>(), vm.state.value.sessions.map { it.id })
      assertEquals(1L, vm.state.value.deletedId)
      assertEquals(listOf(1L), repo.pendingDeletes())
      advanceTimeBy(5_001)
      runCurrent()
      assertNull(vm.state.value.deletedId)
      assertEquals(emptyList<Long>(), repo.pendingDeletes())
      assertNull(repo.session(1).first())
    }

  @Test
  fun undo_bringsTheSameRowBack() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      runCurrent()
      val before = vm.state.value.sessions
      vm.onDelete(1)
      runCurrent()
      vm.onUndo()
      runCurrent()
      assertNull(vm.state.value.deletedId)
      assertEquals(before, vm.state.value.sessions)
      advanceTimeBy(6_000)
      runCurrent()
      assertEquals(before, vm.state.value.sessions)
    }

  @Test
  fun deleteOfTheRecordingSession_doesNothing() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      runCurrent()
      recording.value = 1
      runCurrent()
      assertEquals(1L, vm.state.value.recordingId)
      vm.onDelete(1)
      runCurrent()
      assertNull(vm.state.value.deletedId)
      assertEquals(listOf(1L), vm.state.value.sessions.map { it.id })
    }

  @Test
  fun secondDelete_movesTheBar_andUndoRestoresOnlyTheNewest() =
    runTest(dispatcher) {
      val second = repo.startSession(2_000)
      repo.renameSession(second, "Second")
      vm.state.launchIn(backgroundScope)
      runCurrent()
      vm.onDelete(1)
      runCurrent()
      vm.onDelete(second)
      runCurrent()
      assertEquals(second, vm.state.value.deletedId)
      vm.onUndo()
      runCurrent()
      assertEquals(listOf(second), vm.state.value.sessions.map { it.id })
      assertNull(repo.session(1).first())
    }

  @Test
  fun repeatedDeleteOfThePendingId_keepsItRestorable() =
    runTest(dispatcher) {
      vm.state.launchIn(backgroundScope)
      runCurrent()
      vm.onDelete(1)
      runCurrent()
      vm.onDelete(1)
      runCurrent()
      assertEquals(listOf(1L), repo.pendingDeletes())
      vm.onUndo()
      runCurrent()
      assertEquals(listOf(1L), vm.state.value.sessions.map { it.id })
    }
}
