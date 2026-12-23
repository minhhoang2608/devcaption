package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeGlossaryRepositoryTest {
  private val repo = FakeGlossaryRepository()

  private suspend fun terms(q: String) = repo.observe(q).first().map { it.term }

  @Test
  fun searchIsDiacriticAndCaseInsensitive() = runTest {
    for (q in listOf("trien khai", "TRIỂN KHAI")) {
      val t = terms(q)
      assertTrue("triển khai" in t && "deploy" in t, q)
    }
    assertTrue("deploy" in terms("Deploy"))
    assertEquals(6, terms("").size)
    assertTrue(terms("zzz").isEmpty())
  }

  @Test
  fun observeEmitsOnChanges() = runTest {
    repo.observe("").test {
      assertEquals(6, awaitItem().size)
      val id = repo.add(GlossaryEntry(term = "bug", translation = "lỗi"))
      assertEquals(7, awaitItem().size)
      repo.update(GlossaryEntry(id, "bug", "sâu"))
      assertTrue(awaitItem().any { it.translation == "sâu" })
      repo.delete(GlossaryEntry(id, "bug", "sâu"))
      assertEquals(6, awaitItem().size)
    }
  }

  @Test
  fun deleteThenRestoreKeepsId() = runTest {
    val e = repo.all().first { it.term == "backlog" }
    repo.delete(e)
    assertTrue(e !in repo.all())
    repo.restore(e)
    assertTrue(e in repo.all())
    assertTrue(e in repo.observe("backlog").first())
  }

  @Test
  fun restore_whenTermWasAddedAgain_keepsNewEntry_returnsFalse() = runTest {
    val e = repo.all().first { it.term == "deploy" }
    repo.delete(e)
    repo.add(GlossaryEntry(term = "Deploy", translation = "mới"))
    assertTrue(!repo.restore(e))
    assertTrue(e !in repo.all())
    assertEquals(1, repo.all().count { it.term.equals("deploy", ignoreCase = true) })
  }

  @Test
  fun restore_whenFolded_termClashes_returnsFalse() = runTest {
    val e = GlossaryEntry(50, "trien khai", "x")
    assertTrue(!repo.restore(e))
  }

  @Test
  fun restore_returnsTrue_whenFree() = runTest {
    val e = repo.all().first { it.term == "backlog" }
    repo.delete(e)
    assertTrue(repo.restore(e))
  }

  @Test
  fun upsertByTerm() = runTest {
    val id = repo.upsertByTerm(GlossaryEntry(term = "DEPLOY", translation = "x"))
    assertEquals(1L, id)
    assertEquals(6, repo.all().size)
    assertEquals("x", repo.all().first { it.id == 1L }.translation)
    val newId = repo.upsertByTerm(GlossaryEntry(term = "hotfix", translation = "vá nóng"))
    assertEquals(7, repo.all().size)
    assertTrue(newId > 6)
  }

  @Test
  fun addReturnsUniqueIdsAndUpdateTouchesOnlyMatch() = runTest {
    val a = repo.add(GlossaryEntry(term = "a", translation = "a"))
    val b = repo.add(GlossaryEntry(term = "b", translation = "b"))
    assertTrue(a != b)
    repo.update(GlossaryEntry(a, "a", "changed"))
    assertEquals("b", repo.all().first { it.id == b }.translation)
    assertEquals("deploy", repo.all().first { it.id == 1L }.term)
  }
}
