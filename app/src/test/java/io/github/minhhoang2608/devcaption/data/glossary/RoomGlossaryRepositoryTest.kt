package io.github.minhhoang2608.devcaption.data.glossary

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomGlossaryRepositoryTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private lateinit var db: AppDatabase
  private lateinit var repo: RoomGlossaryRepository

  @Before
  fun setUp() {
    db = AppDatabase.inMemory(context)
    repo = RoomGlossaryRepository(db)
  }

  @After fun tearDown() = db.close()

  private suspend fun terms(q: String) = repo.observe(q).first().map { it.term }

  @Test
  fun findsVietnameseRowWithoutDiacriticsOrCase() = runBlocking {
    repo.add(GlossaryEntry(term = "triển khai", translation = "Deploy"))
    repo.add(GlossaryEntry(term = "other", translation = "khác"))
    for (q in listOf("trien khai", "TRIỂN KHAI", "deploy", " Deploy ")) {
      assertEquals(q, listOf("triển khai"), terms(q))
    }
  }

  @Test
  fun likeWildcardsInQueryAreLiteral() = runBlocking {
    repo.add(GlossaryEntry(term = "deploy", translation = "triển khai"))
    assertEquals(emptyList<String>(), terms("%"))
    assertEquals(emptyList<String>(), terms("_"))
    repo.add(GlossaryEntry(term = "100%", translation = "x"))
    assertEquals(listOf("100%"), terms("%"))
  }

  @Test
  fun addUpdateDeletePersistAcrossNewDatabaseInstance(): Unit = runBlocking {
    val name = "glossary-persist-test.db"
    context.deleteDatabase(name)
    fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
    var file = open()
    var r = RoomGlossaryRepository(file)
    val a = r.add(GlossaryEntry(term = "alpha", translation = "một"))
    val b = r.add(GlossaryEntry(term = "beta", translation = "hai"))
    r.add(GlossaryEntry(term = "gamma", translation = "ba"))
    r.update(GlossaryEntry(id = a, term = "alpha", translation = "một (sửa)"))
    r.delete(GlossaryEntry(id = b, term = "beta", translation = "hai"))
    file.close()
    file = open()
    r = RoomGlossaryRepository(file)
    assertEquals(
      listOf("alpha" to "một (sửa)", "gamma" to "ba"),
      r.all().map { it.term to it.translation },
    )
    file.close()
    context.deleteDatabase(name)
  }

  @Test
  fun deleteThenRestoreReturnsIdenticalEntry() = runBlocking {
    val id =
      repo.add(
        GlossaryEntry(term = "mock", translation = "giả lập", keepEnglish = true, note = "n")
      )
    val original = repo.all().single()
    assertEquals(id, original.id)
    repo.delete(original)
    assertEquals(emptyList<GlossaryEntry>(), repo.all())
    repo.restore(original)
    assertEquals(listOf(original), repo.all())
  }

  @Test
  fun restore_whenTermWasAddedAgain_keepsNewRow_returnsFalse() = runBlocking {
    repo.add(GlossaryEntry(term = "triển khai", translation = "cũ"))
    val old = repo.all().single()
    repo.delete(old)
    repo.add(GlossaryEntry(term = "Trien khai", translation = "mới"))
    assertEquals(false, repo.restore(old))
    assertEquals(listOf("mới"), repo.all().map { it.translation })
    repo.delete(repo.all().single())
    repo.add(GlossaryEntry(term = "TRIỂN KHAI", translation = "mới2"))
    assertEquals(false, repo.restore(old))
    assertEquals(listOf("mới2"), repo.all().map { it.translation })
  }

  @Test
  fun restore_returnsTrue_whenFree() = runBlocking {
    repo.add(GlossaryEntry(term = "mock", translation = "giả lập"))
    val old = repo.all().single()
    repo.delete(old)
    assertEquals(true, repo.restore(old))
    assertEquals(listOf(old), repo.all())
  }

  @Test
  fun restore_withNullNoteAndTranslateVi_roundTrips() = runBlocking {
    repo.add(GlossaryEntry(term = "mock", translation = "giả lập", keepEnglish = false))
    val original = repo.observe("").first().single()
    assertEquals(null, original.note)
    repo.delete(original)
    repo.restore(original)
    assertEquals(listOf(original), repo.observe("").first())
    assertEquals(false, repo.observe("").first().single().keepEnglish)
  }

  @Test
  fun upsertByTermUpdatesExistingRowIgnoringCase() = runBlocking {
    val id = repo.add(GlossaryEntry(term = "deploy", translation = "cũ"))
    val used = repo.upsertByTerm(GlossaryEntry(term = " Deploy ", translation = "triển khai"))
    assertEquals(id, used)
    val all = repo.all()
    assertEquals(1, all.size)
    assertEquals("triển khai", all.single().translation)
    assertEquals(" Deploy ", all.single().term)
  }

  @Test
  fun upsertByTermInsertsWhenAbsent() = runBlocking {
    repo.add(GlossaryEntry(term = "deploy", translation = "a"))
    val id = repo.upsertByTerm(GlossaryEntry(term = "merge", translation = "b"))
    assertEquals(2, repo.all().size)
    assertEquals("merge", repo.all().single { it.id == id }.term)
  }

  @Test
  fun searchSortedByTermFolded() = runBlocking {
    repo.add(GlossaryEntry(term = "Zeta", translation = "z"))
    repo.add(GlossaryEntry(term = "đăng nhập", translation = "login"))
    repo.add(GlossaryEntry(term = "Alpha", translation = "a"))
    assertEquals(listOf("Alpha", "đăng nhập", "Zeta"), terms(""))
    assertEquals(listOf("Alpha", "đăng nhập", "Zeta"), repo.all().map { it.term })
  }

  @Test
  fun emptyOrBlankQueryReturnsEverything() = runBlocking {
    repo.add(GlossaryEntry(term = "a", translation = "x"))
    repo.add(GlossaryEntry(term = "b", translation = "y"))
    assertEquals(2, terms("").size)
    assertEquals(2, terms("   ").size)
  }

  @Test
  fun observeEmitsAgainOnChange() = runBlocking {
    val seen = mutableListOf<Int>()
    val job = launch { repo.observe("").collect { seen += it.size } }
    withTimeout(5_000) { while (seen.isEmpty()) delay(10) }
    repo.add(GlossaryEntry(term = "x", translation = "y"))
    withTimeout(5_000) { while (seen.lastOrNull() != 1) delay(10) }
    job.cancel()
    assertEquals(0, seen.first())
  }

  @Test
  fun foldedColumnsFilledOnWrite() = runBlocking {
    val id = repo.add(GlossaryEntry(term = " Đăng Nhập ", translation = "Log In"))
    fun folded() =
      db.openHelper.readableDatabase
        .query("SELECT termFolded, translationFolded FROM glossary WHERE id = $id")
        .use {
          it.moveToFirst()
          it.getString(0) to it.getString(1)
        }
    assertEquals("dang nhap" to "log in", folded())
    repo.update(GlossaryEntry(id = id, term = "Đăng xuất", translation = "Đã Thoát"))
    assertEquals("dang xuat" to "da thoat", folded())
  }
}
