package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomSessionRepositoryTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private lateinit var db: AppDatabase
  private lateinit var repo: RoomSessionRepository

  @Before
  fun setUp() {
    db = AppDatabase.inMemory(context)
    repo = RoomSessionRepository(db.sessionDao())
  }

  @After fun tearDown() = db.close()

  private fun seg(
    en: String,
    vi: String? = null,
    engine: CaptionSource? = null,
    startMs: Long = 0,
    speaker: Int = 0,
  ) = TranscriptSegment(0, 0, speaker, startMs, en, vi, engine)

  private suspend fun seed(r: SessionRepository, startedAt: Long = 1000): Long {
    val id = r.startSession(startedAt)
    r.renameSession(id, "Sprint planning")
    r.appendSegment(
      id,
      seg(
        "Let's prepare a rollback plan for the release.",
        "Hãy chuẩn bị kế hoạch rollback cho bản phát hành.",
        CaptionSource.Online,
      ),
    )
    r.appendSegment(
      id,
      seg(
        "We deploy to staging on Friday.",
        "Chúng ta triển khai lên staging vào thứ Sáu.",
        CaptionSource.Offline,
        startMs = 8_000,
        speaker = 1,
      ),
    )
    r.finishSession(id, 1500)
    return id
  }

  @Test
  fun startAppendTwoFinish1500() = runBlocking {
    val id = seed(repo)
    val list = repo.sessions("").first()
    assertEquals(1, list.size)
    val s = list.single()
    assertEquals(1500, s.durationSec)
    assertEquals(1, s.llmCalls)
    assertEquals(1, s.offlineCalls)
    assertEquals("Sprint planning", s.title)
    assertEquals(id, s.id)
  }

  @Test
  fun updateTranslationChangesCounts() = runBlocking {
    val id = repo.startSession(1)
    val seg = repo.appendSegment(id, seg("hello"))
    assertEquals(0, repo.sessions("").first().single().llmCalls)
    repo.updateSegmentTranslation(seg, "xin chào", CaptionSource.Online)
    assertEquals(1, repo.sessions("").first().single().llmCalls)
    repo.updateSegmentTranslation(seg, "xin chào", CaptionSource.Offline)
    val s = repo.sessions("").first().single()
    assertEquals(0, s.llmCalls)
    assertEquals(1, s.offlineCalls)
    assertEquals("xin chào", repo.session(id).first()!!.segments.single().textVi)
    repo.updateSegmentTranslation(9999, "x", CaptionSource.Online)
  }

  @Test
  fun updateEnglishReplacesTextAndIsSearchable() = runBlocking {
    val id = repo.startSession(1)
    val seg = repo.appendSegment(id, seg("We deploy"))
    repo.updateSegmentEnglish(seg, "We deploy to staging on Friday.")
    val segment = repo.session(id).first()!!.segments.single()
    assertEquals("We deploy to staging on Friday.", segment.textEn)
    assertEquals(listOf(id), repo.sessions("staging").first().map { it.id })
    assertEquals(1, repo.searchSegments(id, "friday").first().size)
    repo.updateSegmentEnglish(9999, "x")
  }

  @Test
  fun renamePersistsAcrossReopen() = runBlocking {
    val name = "reopen-test.db"
    context.deleteDatabase(name)
    fun open() =
      Room.databaseBuilder(context, AppDatabase::class.java, name)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
        .allowMainThreadQueries()
        .build()
    val first = open()
    val id =
      RoomSessionRepository(first.sessionDao()).run {
        startSession(5).also { renameSession(it, "Sprint planning") }
      }
    first.close()
    val second = open()
    val title = RoomSessionRepository(second.sessionDao()).sessions("").first().single().title
    second.close()
    context.deleteDatabase(name)
    assertEquals("Sprint planning", title)
    assertNotNull(id)
  }

  @Test
  fun speakersPersistAcrossReopen() = runBlocking {
    val name = "reopen-speakers.db"
    context.deleteDatabase(name)
    fun open() =
      Room.databaseBuilder(context, AppDatabase::class.java, name)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
        .allowMainThreadQueries()
        .build()
    val first = open()
    val id =
      RoomSessionRepository(first.sessionDao()).run {
        startSession(5).also {
          saveSpeaker(it, 0, SpeakerInfo("Sarah"))
          saveSpeaker(it, 1, SpeakerInfo(isMe = true))
        }
      }
    first.close()
    val second = open()
    val stored = RoomSessionRepository(second.sessionDao()).speakers(id).first()
    second.close()
    context.deleteDatabase(name)
    assertEquals(mapOf(0 to SpeakerInfo("Sarah"), 1 to SpeakerInfo(isMe = true)), stored)
  }

  @Test
  fun searchRollbackAndTrienKhai() = runBlocking {
    val id = seed(repo)
    for (q in listOf("rollback", "trien khai", "Triển khai", "sprint", "r", "kế hoạch")) {
      assertEquals(q, listOf(id), repo.sessions(q).first().map { it.id })
    }
    assertEquals(emptyList<Long>(), repo.sessions("kubernetes").first().map { it.id })
    val hits = repo.searchSegments(id, "trien khai").first()
    assertEquals(1, hits.size)
    assertEquals("We deploy to staging on Friday.", hits.single().textEn)
    assertEquals(2, repo.searchSegments(id, "").first().size)
    assertEquals(emptyList<TranscriptSegment>(), repo.searchSegments(id, "zzz").first())
  }

  @Test
  fun sessionSearchFindsWordsNextToUnicodePunctuation() = runBlocking {
    val id = repo.startSession(1)
    val en = listOf("“deploy”", "server—deploy", "…deploy", "a\u00A0deploy")
    en.forEachIndexed { i, t ->
      repo.appendSegment(id, seg(t, if (i == 0) "—triển khai…" else null, startMs = i * 10L))
    }
    val other = repo.startSession(2)
    repo.appendSegment(other, seg("nothing"))
    assertEquals(listOf(id), repo.sessions("deploy").first().map { it.id })
    assertEquals(en, repo.searchSegments(id, "deploy").first().map { it.textEn })
    assertEquals(listOf(en[0]), repo.searchSegments(id, "trien khai").first().map { it.textEn })
  }

  @Test
  fun searchMatchesFake() = runBlocking {
    seed(repo)
    val fake = FakeSessionRepository()
    for (q in
      listOf("rollback", "trien", "deploy", "roll", "x", "friday on", "ploy", "zzz", "100%")) {
      assertEquals(
        q,
        fake.sessions(q).first().map { it.title },
        repo.sessions(q).first().map { it.title },
      )
    }
  }

  @Test
  fun segmentWithoutFinishIsReadBack() = runBlocking {
    val id = repo.startSession(1)
    repo.appendSegment(id, seg("only english"))
    val d = repo.session(id).first()!!
    assertEquals(0, d.summary.durationSec)
    val s = d.segments.single()
    assertEquals("only english", s.textEn)
    assertNull(s.textVi)
    assertNull(s.engine)
    assertEquals(id, s.sessionId)
  }

  @Test
  fun segmentsOrderedByStartMsAndFlowReEmits() = runBlocking {
    val id = repo.startSession(1)
    repo.appendSegment(id, seg("late", startMs = 5))
    repo.appendSegment(id, seg("early", startMs = 1))
    assertEquals(listOf("early", "late"), repo.session(id).first()!!.segments.map { it.textEn })
    repo.appendSegment(id, seg("middle", startMs = 3))
    assertEquals(3, repo.session(id).first()!!.segments.size)
    assertNull(repo.session(777).first())
  }

  @Test
  fun newestSessionFirst() = runBlocking {
    val a = repo.startSession(1)
    val b = repo.startSession(2)
    assertEquals(listOf(b, a), repo.sessions("").first().map { it.id })
  }

  @Test
  fun deleteSessionDeletesSegments() = runBlocking {
    val a = seed(repo)
    val b = seed(repo, 2000)
    repo.deleteSession(a)
    assertNull(repo.session(a).first())
    assertEquals(0, repo.searchSegments(a, "").first().size)
    assertEquals(listOf(b), repo.sessions("rollback").first().map { it.id })
    assertEquals(2, repo.session(b).first()!!.segments.size)
    val cursor = db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM segment")
    cursor.use {
      it.moveToFirst()
      assertEquals(2, it.getInt(0))
    }
    repo.deleteSession(12345)
  }

  @Test
  fun speakersRoundTripWithMeFlagAndPaletteColour() = runBlocking {
    val id = repo.startSession(1)
    repo.saveSpeaker(id, 1, SpeakerInfo("  Sarah ", isMe = true))
    repo.saveSpeaker(id, 7, SpeakerInfo("Bob"))
    assertEquals(
      mapOf(1 to SpeakerInfo("Sarah", true), 7 to SpeakerInfo("Bob")),
      repo.speakers(id).first(),
    )
    val colors = db.sessionDao().observeSpeakers(id).first().associate { it.index to it.color }
    assertEquals(mapOf(1 to 1, 7 to 1), colors)
  }

  @Test
  fun blankSpeakerNameIsStoredAsNullAndUpsertReplaces() = runBlocking {
    val id = repo.startSession(1)
    repo.saveSpeaker(id, 0, SpeakerInfo("Sarah"))
    repo.saveSpeaker(id, 0, SpeakerInfo("   "))
    assertEquals(null, db.sessionDao().observeSpeakers(id).first().single().name)
  }

  @Test
  fun speakerForUnknownSessionIsIgnoredAndDeleteRemovesSpeakers() = runBlocking {
    repo.saveSpeaker(99, 0, SpeakerInfo("X"))
    assertEquals(emptyMap<Int, SpeakerInfo>(), repo.speakers(99).first())
    val id = repo.startSession(1)
    repo.appendSegment(id, seg("hi", speaker = 1))
    repo.saveSpeaker(id, 1, SpeakerInfo("Sarah"))
    assertEquals(1, repo.session(id).first()!!.segments.size)
    repo.deleteSession(id)
    assertEquals(emptyMap<Int, SpeakerInfo>(), repo.speakers(id).first())
    assertEquals(0, db.sessionDao().observeSpeakers(id).first().size)
  }

  @Test
  fun renameSurvivesReopeningTheDatabaseFile() = runBlocking {
    val name = "rename-reopen-test.db"
    context.deleteDatabase(name)
    val first = AppDatabase.build(context, name)
    val id =
      RoomSessionRepository(first.sessionDao()).run {
        startSession(1000).also { renameSession(it, "Demo E2E") }
      }
    first.close()
    val second = AppDatabase.build(context, name)
    try {
      val titles = RoomSessionRepository(second.sessionDao()).sessions("").first().map { it.title }
      assertEquals(listOf("Demo E2E"), titles)
      assertNotNull(id)
    } finally {
      second.close()
      context.deleteDatabase(name)
    }
  }

  @Test
  fun latestSession_nullWhenEmpty_thenNewest_updatesOnInsertAndDelete() = runBlocking {
    assertNull(repo.latestSession.first())
    val a = repo.startSession(1000)
    assertEquals(a, repo.latestSession.first()!!.id)
    val b = repo.startSession(2000)
    assertEquals(b, repo.latestSession.first()!!.id)
    // A tie on startedAt is broken by id.
    val c = repo.startSession(2000)
    assertEquals(c, repo.latestSession.first()!!.id)
    repo.deleteSession(c)
    assertEquals(b, repo.latestSession.first()!!.id)
    repo.deleteSession(b)
    repo.deleteSession(a)
    assertNull(repo.latestSession.first())
  }
}
