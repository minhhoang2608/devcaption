package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Committing a hidden session removes its rows and search entries, and nothing else. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomSessionHardDeleteTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private lateinit var db: AppDatabase
  private lateinit var repo: RoomSessionRepository

  @Before
  fun setUp() {
    db = AppDatabase.inMemory(context)
    repo = RoomSessionRepository(db.sessionDao())
  }

  @After fun tearDown() = db.close()

  private fun count(sql: String): Int =
    db.openHelper.readableDatabase.query(sql).use {
      it.moveToFirst()
      it.getInt(0)
    }

  @Test
  fun commitRemovesSessionRowsAndSearchIndexButKeepsHistoryAndGlossary() = runBlocking {
    db
      .historyDao()
      .insert(
        HistoryEntity(
          source = "Deploy",
          result = "Triển khai",
          sourceFolded = "deploy",
          resultFolded = "trien khai",
          direction = "EN_VI",
          engine = "Online",
          createdAt = 1,
        )
      )
    db.glossaryDao().insert(GlossaryEntity(term = "deploy", termFolded = "deploy"))
    val id = repo.startSession(1)
    repo.appendSegment(id, TranscriptSegment(0, id, 0, 0, "rollback plan", "kế hoạch", null))
    repo.saveSpeaker(id, 0, io.github.minhhoang2608.devcaption.domain.SpeakerInfo("Sarah"))
    repo.hideSession(id)
    assertEquals(1, count("SELECT COUNT(*) FROM segment"))
    assertEquals(emptyList<Any>(), repo.sessions("rollback").first())

    repo.deleteSession(id)
    assertEquals(0, count("SELECT COUNT(*) FROM session"))
    assertEquals(0, count("SELECT COUNT(*) FROM segment"))
    assertEquals(0, count("SELECT COUNT(*) FROM speaker"))
    assertEquals(1, count("SELECT COUNT(*) FROM history"))
    assertEquals(1, count("SELECT COUNT(*) FROM glossary"))
  }
}
