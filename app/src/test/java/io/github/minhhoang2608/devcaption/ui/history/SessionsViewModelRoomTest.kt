package io.github.minhhoang2608.devcaption.ui.history

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.data.db.RoomSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSummaryRetry
import io.github.minhhoang2608.devcaption.data.fake.seed
import io.github.minhhoang2608.devcaption.domain.SessionDeletion
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import java.time.Clock
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The E2E flow `live-session-history` renames session 2 and relaunches the app on the same database
 * file. This test does the same through [TranscriptViewModel] and [SessionsViewModel] on a real
 * Room database.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionsViewModelRoomTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val name = "sessions-vm-rename-test.db"

  @Before
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    context.deleteDatabase(name)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
    context.deleteDatabase(name)
  }

  /** The store is cleared before its database closes, so no query outlives it. */
  private fun viewModel(store: ViewModelStore, repo: SessionRepository): SessionsViewModel =
    ViewModelProvider(
      store,
      SessionsViewModel.factory(
        repo,
        Clock.systemUTC(),
        SessionDeletion(
          repo,
          MutableStateFlow(null),
          5_000,
          CoroutineScope(Dispatchers.Unconfined),
        ),
        MutableStateFlow(null),
      ),
    )[SessionsViewModel::class.java]

  @Test
  fun renamePersistsInRoomAcrossRelaunch() = runBlocking {
    val first = AppDatabase.build(context, name)
    val firstStore = ViewModelStore()
    val liveId =
      try {
        val repo = RoomSessionRepository(first.sessionDao())
        repo.seed(FakeSessionRepository.FIXTURE)
        val id = repo.startSession(FakeSessionRepository.FIXTURE_START_MILLIS + 60_000)
        repo.renameSession(id, "Phiên 11/12/2026 06:57")
        repo.finishSession(id, 30)
        val vm = viewModel(firstStore, repo)
        ViewModelProvider(
            firstStore,
            TranscriptViewModel.factory(
              id,
              repo,
              SpeakerLabels("Người %d"),
              "Tôi",
              DateTimeFormatter.ISO_INSTANT,
              FakeSummaryRetry(),
            ),
          )[TranscriptViewModel::class.java]
          .rename("  Demo E2E ")
        val shown =
          withTimeout(5_000) {
            vm.state.first { s -> s.sessions.any { it.id == id && it.title == "Demo E2E" } }
          }
        assertEquals("Sprint planning", shown.sessions.single { it.id == 1L }.title)
        id
      } finally {
        firstStore.clear()
        first.close()
      }
    assertEquals(2L, liveId)

    // A new process: new database instance, repository and view model on the same file.
    val second = AppDatabase.build(context, name)
    val secondStore = ViewModelStore()
    try {
      val vm = viewModel(secondStore, RoomSessionRepository(second.sessionDao()))
      val sessions = withTimeout(5_000) { vm.state.first { it.sessions.size == 2 } }.sessions
      assertEquals("Demo E2E", sessions.single { it.id == liveId }.title)
    } finally {
      secondStore.clear()
      second.close()
    }
  }
}
