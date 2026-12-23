package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repo = FakeSessionRepository()
  private lateinit var vm: SessionsViewModel

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = SessionsViewModel(repo)
  }

  @AfterEach
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun renameUpdatesCard() =
    runTest(dispatcher) {
      val job = vm.state.launchIn(backgroundScope)
      vm.onRename(1, "  Retro  ")
      advanceUntilIdle()
      assertEquals("Retro", vm.state.value.sessions.single().title)
      vm.onRename(1, "   ")
      advanceUntilIdle()
      assertEquals("Retro", vm.state.value.sessions.single().title)
      job.cancel()
    }

  @Test
  fun queryIsShownBeforeItsResults() =
    runTest(dispatcher) {
      val slow =
        object : SessionRepository by repo {
          override fun sessions(query: String): Flow<List<SessionSummary>> =
            if (query.isEmpty()) repo.sessions(query) else flow { awaitCancellation() }
        }
      vm = SessionsViewModel(slow)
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
}
