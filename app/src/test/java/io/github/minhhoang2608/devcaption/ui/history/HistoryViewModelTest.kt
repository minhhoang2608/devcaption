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
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
      vm.onDelete(item("alpha", 1).copy(id = a))
      assertEquals(listOf(b), ids())
      val c = repo.add(item("alpha two", 3))
      vm.onQueryChange("alpha")
      assertEquals(listOf(c), ids())
      vm.onDelete(item("alpha two", 3).copy(id = c))
      assertEquals(emptyList<Long>(), ids())
    }

  private fun TestScope.advance(millis: Long) {
    advanceTimeBy(millis)
    runCurrent()
  }

  private fun TestScope.addTwo(): Pair<HistoryItem, HistoryItem> {
    collect()
    backgroundScope.launch {
      repo.add(item("one", 1).copy(favorite = true))
      repo.add(item("two", 2))
    }
    runCurrent()
    val (newest, oldest) = vm.state.value.items
    return oldest to newest
  }

  @Test
  fun undoIsOfferedForFiveSeconds() =
    runTest(dispatcher) {
      val (a, b) = addTwo()
      vm.onDelete(a)
      runCurrent()
      assertEquals(listOf(b), vm.state.value.items)
      assertEquals(a, vm.state.value.deleted)
      advance(4_999)
      assertEquals(a, vm.state.value.deleted)
      advance(1)
      assertNull(vm.state.value.deleted)
      vm.onUndo()
      runCurrent()
      assertEquals(listOf(b), vm.state.value.items)
    }

  @Test
  fun undoStaysForTheGivenWindow() =
    runTest(dispatcher) {
      vm =
        HistoryViewModel(repo, Clock.fixed(Instant.ofEpochMilli(1_000_000), ZoneOffset.UTC), 30_000)
      val (a, b) = addTwo()
      vm.onDelete(a)
      advance(29_999)
      assertEquals(a, vm.state.value.deleted)
      vm.onUndo()
      runCurrent()
      assertEquals(listOf(b, a), vm.state.value.items)
      assertTrue(vm.state.value.items.last().favorite)
      vm.onDelete(b)
      advance(30_000)
      assertNull(vm.state.value.deleted)
    }

  @Test
  fun undoRestoresTheSameItemWithItsFavorite() =
    runTest(dispatcher) {
      val (a, b) = addTwo()
      vm.onDelete(a)
      advance(4_000)
      vm.onUndo()
      runCurrent()
      assertNull(vm.state.value.deleted)
      assertEquals(listOf(b, a), vm.state.value.items)
      assertTrue(vm.state.value.items.last().favorite)
      advance(5_000)
      assertEquals(listOf(b, a), vm.state.value.items)
    }

  @Test
  fun secondDeleteReplacesTheFirstAndRestartsTheTime() =
    runTest(dispatcher) {
      val (a, b) = addTwo()
      vm.onDelete(a)
      advance(3_000)
      vm.onDelete(b)
      advance(4_999)
      assertEquals(b, vm.state.value.deleted)
      vm.onUndo()
      runCurrent()
      assertEquals(listOf(b), vm.state.value.items)
    }

  @Test
  fun nothingSaved_onlyAfterTheUnfilteredListWasRead() =
    runTest(dispatcher) {
      assertFalse(vm.state.value.nothingSaved)
      collect()
      runCurrent()
      assertTrue(vm.state.value.nothingSaved)
      val a = repo.add(item("one", 1))
      runCurrent()
      assertFalse(vm.state.value.nothingSaved)
      vm.onQueryChange("zzz")
      runCurrent()
      assertEquals(emptyList<HistoryItem>(), vm.state.value.items)
      assertFalse(vm.state.value.nothingSaved)
      vm.onQueryChange("")
      vm.onFavoritesOnlyChange(true)
      runCurrent()
      assertEquals(emptyList<HistoryItem>(), vm.state.value.items)
      assertFalse(vm.state.value.nothingSaved)
      vm.onFavoritesOnlyChange(false)
      repo.delete(a)
      runCurrent()
      assertTrue(vm.state.value.nothingSaved)
    }

  @Test
  fun clearedSearch_doesNotLookLikeNothingSaved_whileTheListIsRead() =
    runTest(dispatcher) {
      val slow =
        object : HistoryRepository by repo {
          override fun observe(query: String, favoritesOnly: Boolean): Flow<List<HistoryItem>> =
            if (query.isEmpty()) flow { awaitCancellation() }
            else repo.observe(query, favoritesOnly)
        }
      vm = HistoryViewModel(slow, Clock.fixed(Instant.ofEpochMilli(1234), ZoneOffset.UTC))
      collect()
      vm.onQueryChange("zzz")
      runCurrent()
      vm.onQueryChange("")
      runCurrent()
      assertEquals("", vm.state.value.query)
      assertFalse(vm.state.value.nothingSaved)
    }

  @Test
  fun nothingSaved_isForgottenAfterTheScreenIsLeft() =
    runTest(dispatcher) {
      val screen = vm.state.launchIn(backgroundScope)
      runCurrent()
      assertTrue(vm.state.value.nothingSaved)
      screen.cancel()
      advance(5_001)
      repo.add(item("one", 1))
      // What the screen shows first when it opens again.
      assertFalse(vm.state.value.nothingSaved)
    }

  @Test
  fun savedRows_areKeptAfterTheScreenIsLeft() =
    runTest(dispatcher) {
      val a = repo.add(item("one", 1))
      val screen = vm.state.launchIn(backgroundScope)
      runCurrent()
      screen.cancel()
      advance(5_001)
      assertEquals(listOf(a), vm.state.value.items.map { it.id })
    }
}
