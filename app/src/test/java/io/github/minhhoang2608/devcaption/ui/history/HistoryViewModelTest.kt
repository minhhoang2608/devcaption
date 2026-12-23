package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repo = FakeHistoryRepository()
  private lateinit var vm: HistoryViewModel

  @BeforeEach
  fun setUp() {
    Dispatchers.setMain(dispatcher)
    vm = HistoryViewModel(repo, Clock.fixed(Instant.ofEpochMilli(1234), ZoneOffset.UTC))
  }

  @AfterEach
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun item(result: String, createdAt: Long, source: String = "src") =
    HistoryItem(
      source = source,
      result = result,
      direction = Direction.EN_VI,
      engine = "OpenRouter",
      createdAt = createdAt,
    )

  private fun TestScope.ids(): List<Long> {
    advanceUntilIdle()
    return vm.state.value.items.map { it.id }
  }

  private fun TestScope.collect() {
    vm.state.onEach {}.launchIn(backgroundScope)
  }

  @Test
  fun newestFirst() =
    runTest(dispatcher) {
      collect()
      val a = repo.add(item("one", 1))
      val b = repo.add(item("two", 2))
      assertEquals(listOf(b, a), ids())
    }

  @Test
  fun searchIgnoresCaseAndDiacritics() =
    runTest(dispatcher) {
      collect()
      val a = repo.add(item("Triển khai thất bại", 1))
      repo.add(item("other", 2))
      vm.onQueryChange("trien khai")
      assertEquals(listOf(a), ids())
      assertEquals("trien khai", vm.state.value.query)
    }

  @Test
  fun queryIsShownBeforeItsResults() =
    runTest(dispatcher) {
      val slow =
        object : HistoryRepository by repo {
          override fun observe(query: String, favoritesOnly: Boolean): Flow<List<HistoryItem>> =
            if (query.isEmpty()) repo.observe(query, favoritesOnly)
            else flow { awaitCancellation() }
        }
      vm = HistoryViewModel(slow, Clock.fixed(Instant.ofEpochMilli(1234), ZoneOffset.UTC))
      collect()
      val a = repo.add(item("one", 1))
      ids()
      vm.onQueryChange("tw")
      assertEquals(listOf(a), ids())
      assertEquals("tw", vm.state.value.query)
    }

  @Test
  fun favoritesFilter() =
    runTest(dispatcher) {
      collect()
      val a = repo.add(item("one", 1))
      repo.add(item("two", 2))
      vm.onToggleFavorite(a, true)
      vm.onFavoritesOnlyChange(true)
      assertEquals(listOf(a), ids())
      assertEquals(true, vm.state.value.favoritesOnly)
      vm.onToggleFavorite(a, false)
      assertEquals(emptyList<Long>(), ids())
      vm.onFavoritesOnlyChange(false)
      assertEquals(2, ids().size)
    }

  @Test
  fun stateCarriesTheClockTimeForTheDayGroups() =
    runTest(dispatcher) {
      collect()
      advanceUntilIdle()
      assertEquals(1234L, vm.state.value.nowMillis)
    }

  @Test
  fun deleteRemovesFromListAndSearch() =
    runTest(dispatcher) {
      collect()
      val a = repo.add(item("alpha", 1))
      val b = repo.add(item("beta", 2))
      vm.onDelete(a)
      assertEquals(listOf(b), ids())
      val c = repo.add(item("alpha two", 3))
      vm.onQueryChange("alpha")
      assertEquals(listOf(c), ids())
      vm.onDelete(c)
      assertEquals(emptyList<Long>(), ids())
    }
}
