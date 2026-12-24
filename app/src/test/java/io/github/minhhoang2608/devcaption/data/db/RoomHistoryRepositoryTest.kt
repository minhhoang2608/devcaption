package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomHistoryRepositoryTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private lateinit var db: AppDatabase
  private lateinit var repo: RoomHistoryRepository

  @Before
  fun setUp() {
    db = AppDatabase.inMemory(context)
    repo = RoomHistoryRepository(db.historyDao())
  }

  @After fun tearDown() = db.close()

  private fun item(source: String, result: String, at: Long = 1, fav: Boolean = false) =
    HistoryItem(
      source = source,
      result = result,
      direction = Direction.EN_VI,
      engine = "test",
      favorite = fav,
      createdAt = at,
    )

  private suspend fun HistoryRepository.ids(q: String = "", fav: Boolean = false) =
    observe(q, fav).first().map { it.id }

  @Test
  fun newestFirst() = runBlocking {
    val a = repo.add(item("a", "a", 1))
    val b = repo.add(item("b", "b", 2))
    val c = repo.add(item("c", "c", 2))
    assertEquals(listOf(c, b, a), repo.ids())
  }

  @Test
  fun foldedSearchFindsResult() = runBlocking {
    val id = repo.add(item("Deploy failed", "Triển khai thất bại"))
    assertEquals(listOf(id), repo.ids("trien khai"))
    assertEquals(listOf(id), repo.ids("TRIỂN"))
    assertEquals(listOf(id), repo.ids("thất bại"))
    assertEquals(emptyList<Long>(), repo.ids("kubernetes"))
  }

  @Test
  fun searchFindsWordsNextToUnicodePunctuation() = runBlocking {
    val ids =
      listOf("Run “deploy” now", "server—deploy", "…deploy", "then\u00A0deploy").map {
        repo.add(item(it, "x"))
      }
    repo.add(item("nothing here", "y"))
    val vi = repo.add(item("z", "Chạy “triển khai” ngay"))
    for (q in listOf("deploy", "de", "ploy")) {
      assertEquals(q, ids.sorted(), repo.ids(q).sorted())
    }
    assertEquals(listOf(vi), repo.ids("trien khai"))
    assertEquals(listOf(vi), repo.ids("Triển khai"))
  }

  @Test
  fun searchMatchesSourceOnly() = runBlocking {
    val id = repo.add(item("Rollback the release", "Hoàn tác bản phát hành"))
    assertEquals(listOf(id), repo.ids("rollback"))
    assertEquals(listOf(id), repo.ids("roll"))
  }

  @Test
  fun ftsSpecialCharactersDoNotCrash() = runBlocking {
    val id = repo.add(item("deploy NOT now", "triển khai"))
    for (q in listOf("\"", "*", "-", "a\"b*", "NOT", "-deploy", "\"unterminated")) {
      repo.ids(q)
    }
    assertEquals(listOf(id), repo.ids("NOT"))
    assertEquals(emptyList<Long>(), repo.ids("\""))
  }

  @Test
  fun likeFallbackHandlesShortTokensAndWildcards() = runBlocking {
    val a = repo.add(item("100% done", "xong"))
    repo.add(item("snake_case", "x"))
    assertEquals(listOf(a), repo.ids("100%"))
    assertEquals(listOf(a), repo.ids("0"))
  }

  @Test
  fun favoriteToggleAndFavoritesOnly() = runBlocking {
    val a = repo.add(item("one", "một"))
    val b = repo.add(item("two", "hai", 2))
    repo.setFavorite(a, true)
    assertEquals(listOf(a), repo.ids(fav = true))
    assertEquals(listOf(a), repo.ids("one", fav = true))
    assertEquals(emptyList<Long>(), repo.ids("two", fav = true))
    repo.setFavorite(a, false)
    assertEquals(listOf(b, a), repo.ids())
    assertEquals(emptyList<Long>(), repo.ids(fav = true))
  }

  @Test
  fun deleteRemovesFromListAndSearch() = runBlocking {
    val a = repo.add(item("x", "Triển khai"))
    repo.delete(a)
    assertEquals(emptyList<Long>(), repo.ids())
    assertEquals(emptyList<Long>(), repo.ids("trien"))
    db.openHelper.writableDatabase
      .query("SELECT COUNT(*) FROM history_fts WHERE history_fts MATCH 'trien*'")
      .use {
        it.moveToFirst()
        assertEquals(0, it.getInt(0))
      }
  }

  @Test
  fun unknownIdIsNoOp() = runBlocking {
    val a = repo.add(item("x", "y"))
    assertEquals(false, repo.setFavorite(999, true))
    assertEquals(true, repo.setFavorite(a, true))
    repo.setFavorite(a, false)
    repo.delete(999)
    assertEquals(listOf(a), repo.ids())
    assertEquals(false, repo.observe("", false).first().single().favorite)
  }

  @Test
  fun matchesFakeOnTheSameScript() = runBlocking {
    val fake = FakeHistoryRepository()
    suspend fun script(r: HistoryRepository): List<List<Long>> {
      val a = r.add(item("Deploy failed", "Triển khai thất bại", 1))
      val b = r.add(item("Merge conflict", "Xung đột merge", 2))
      val c = r.add(item("Deploy ok", "Triển khai xong", 2))
      r.setFavorite(b, true)
      r.delete(a)
      return listOf("", "deploy", "trien khai", "merge", "xyz").map { r.ids(it) } +
        listOf(r.ids(fav = true), listOf(c))
    }
    assertEquals(script(fake), script(repo))
  }

  @Test
  fun dataSurvivesNewInstance() = runBlocking {
    val name = "history-reopen-test.db"
    context.deleteDatabase(name)
    fun open() =
      Room.databaseBuilder(context, AppDatabase::class.java, name)
        .addMigrations(MIGRATION_1_2)
        .allowMainThreadQueries()
        .build()
    val first = open()
    val saved = item("Persist me", "Lưu tôi", 5, fav = true)
    val id = RoomHistoryRepository(first.historyDao()).add(saved)
    first.close()
    val second = open()
    val items = RoomHistoryRepository(second.historyDao()).observe("luu toi", false).first()
    second.close()
    context.deleteDatabase(name)
    assertEquals(listOf(saved.copy(id = id)), items)
  }

  @Test
  fun restoreKeepsIdCreatedAtFavoriteAndSearch() = runBlocking {
    val id = repo.add(item("Deploy", "Triển khai", 7, fav = true))
    val saved = repo.observe("", false).first().single()
    repo.delete(id)
    assertEquals(emptyList<Long>(), repo.ids())
    repo.restore(saved)
    assertEquals(listOf(saved), repo.observe("", true).first())
    assertEquals(listOf(id), repo.ids("trien khai"))
  }
}
