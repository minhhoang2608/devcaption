package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeHistoryRepositoryTest {
  private val repo = FakeHistoryRepository()

  private fun item(source: String, result: String, at: Long) =
    HistoryItem(
      source = source,
      result = result,
      direction = Direction.EN_VI,
      engine = "x",
      createdAt = at,
    )

  private suspend fun results(q: String = "", fav: Boolean = false) =
    repo.observe(q, fav).first().map { it.result }

  @Test
  fun observeListsNewestFirst() = runTest {
    repo.add(item("a", "t2", 2))
    repo.add(item("b", "t1", 1))
    assertEquals(listOf("t2", "t1"), results())
    repo.observe("", false).test {
      assertEquals(listOf("t2", "t1"), awaitItem().map { it.result })
      repo.add(item("c", "t3", 3))
      assertEquals(listOf("t3", "t2", "t1"), awaitItem().map { it.result })
    }
  }

  @Test
  fun searchFoldsDiacriticsAndCase() = runTest {
    repo.add(item("x", "Triển khai thất bại", 1))
    for (q in listOf("trien khai", "Triển khai", "TRIEN KHAI")) {
      assertEquals(listOf("Triển khai thất bại"), results(q), q)
    }
  }

  @Test
  fun searchMatchesSourceOnly() = runTest {
    repo.add(item("deploy failed", "lỗi", 1))
    assertEquals(listOf("lỗi"), results("deploy"))
  }

  @Test
  fun searchMissReturnsEmpty() = runTest {
    repo.add(item("a", "b", 1))
    assertTrue(results("zzz").isEmpty())
  }

  @Test
  fun favoritesFilter() = runTest {
    val id = repo.add(item("deploy", "triển khai", 1))
    repo.add(item("deploy two", "khác", 2))
    repo.observe("", true).test {
      assertTrue(awaitItem().isEmpty())
      repo.setFavorite(id, true)
      assertEquals(listOf(id), awaitItem().map { it.id })
      repo.setFavorite(id, false)
      assertTrue(awaitItem().isEmpty())
    }
    assertEquals(2, results().size)
  }

  @Test
  fun queryCombinesWithFavoritesOnly() = runTest {
    val a = repo.add(item("deploy", "một", 1))
    repo.add(item("deploy", "hai", 2))
    val c = repo.add(item("other", "ba", 3))
    repo.setFavorite(a, true)
    repo.setFavorite(c, true)
    assertEquals(listOf("một"), results("deploy", true))
  }

  @Test
  fun deleteRemovesFromListAndSearch() = runTest {
    val id = repo.add(item("x", "Triển khai", 1))
    repo.delete(id)
    assertTrue(results().isEmpty())
    assertTrue(results("trien khai").isEmpty())
  }

  @Test
  fun unknownIdIsNoOp() = runTest {
    repo.add(item("x", "y", 1))
    repo.delete(999)
    assertFalse(repo.setFavorite(999, true))
    assertEquals(1, repo.observe("", false).first().size)
    assertTrue(repo.observe("", true).first().isEmpty())
  }

  @Test
  fun addAssignsFreshIds() = runTest {
    val a = repo.add(item("a", "a", 1))
    val b = repo.add(item("b", "b", 1))
    assertTrue(a != b)
    assertEquals(setOf(a, b), repo.observe("", false).first().map { it.id }.toSet())
    assertEquals(listOf(b, a), repo.observe("", false).first().map { it.id })
  }

  @Test
  fun restoreKeepsIdCreatedAtAndFavorite() = runTest {
    val id = repo.add(item("Deploy", "Triển khai", 5).copy(favorite = true))
    val saved = repo.observe("", false).first().single()
    repo.delete(id)
    assertTrue(repo.observe("", false).first().isEmpty())
    repo.restore(saved)
    assertEquals(listOf(saved), repo.observe("", true).first())
    assertEquals(listOf(saved), repo.observe("trien khai", false).first())
    assertTrue(repo.add(item("x", "y", 6)) > id)
  }
}
