package io.github.minhhoang2608.devcaption.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.data.db.RoomSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.seed
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Room repository must behave like the Fake the UI tests were written against. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionRepositoryParityTest {
  private suspend fun scenario(repo: SessionRepository): List<Any?> {
    repo.seed(FakeSessionRepository.FIXTURE)
    val id = repo.startSession(FakeSessionRepository.FIXTURE_START_MILLIS)
    val a =
      repo.appendSegment(
        id,
        TranscriptSegment(0, id, 0, 0, "Can we move the release to Thursday?", null, null),
      )
    repo.appendSegment(
      id,
      TranscriptSegment(0, id, 1, 5_000, "Triển khai xong rồi", "Deployment is done", null),
    )
    repo.updateSegmentTranslation(a, "Dời release sang thứ Năm được không?", CaptionSource.Online)
    repo.finishSession(id, 42)
    repo.renameSession(id, "Triển khai tuần này")
    val out = mutableListOf<Any?>()
    for (q in listOf("", "trien khai", "rollback", "a", "tuan nay", "zzz")) {
      out.add(repo.sessions(q).first())
    }
    out.add(repo.session(id).first())
    out.add(repo.session(999).first())
    out.add(repo.searchSegments(id, "thu").first())
    out.add(repo.searchSegments(id, "").first())
    repo.deleteSession(1)
    out.add(repo.sessions("").first())
    return out
  }

  private suspend fun speakerScenario(repo: SessionRepository): List<Any?> {
    val out = mutableListOf<Any?>()
    val id = repo.startSession(1)
    repo.saveSpeaker(id, 0, SpeakerInfo("  Sarah  "))
    out.add(repo.speakers(id).first())
    repo.saveSpeaker(id, 0, SpeakerInfo("Bob"))
    out.add(repo.speakers(id).first())
    repo.saveSpeaker(id, 0, SpeakerInfo("   "))
    out.add(repo.speakers(id).first())
    repo.saveSpeaker(id, 2, SpeakerInfo("Me", isMe = true))
    repo.saveSpeaker(id, 3, SpeakerInfo(isMe = true))
    out.add(repo.speakers(id).first())
    repo.saveSpeaker(999, 0, SpeakerInfo("Ghost"))
    out.add(repo.speakers(999).first())
    repo.deleteSession(id)
    out.add(repo.speakers(id).first())
    return out
  }

  @Test
  fun speakerBehaviourMatchesBetweenRoomAndFake() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.inMemory(context)
    try {
      val room = speakerScenario(RoomSessionRepository(db.sessionDao()))
      val fake = speakerScenario(FakeSessionRepository.empty())
      assertEquals(fake, room)
      assertEquals(SpeakerInfo("Sarah"), (fake[0] as Map<*, *>)[0])
      assertEquals(SpeakerInfo("Bob"), (fake[1] as Map<*, *>)[0])
      assertEquals(SpeakerInfo(null), (fake[2] as Map<*, *>)[0])
      assertEquals(SpeakerInfo("Me", true), (fake[3] as Map<*, *>)[2])
      assertEquals(SpeakerInfo(null, true), (fake[3] as Map<*, *>)[3])
      assertEquals(emptyMap<Int, SpeakerInfo>(), fake[4])
      assertEquals(emptyMap<Int, SpeakerInfo>(), fake[5])
    } finally {
      db.close()
    }
  }

  private suspend fun hideScenario(repo: SessionRepository): List<Any?> {
    val out = mutableListOf<Any?>()
    val a = repo.startSession(10)
    repo.renameSession(a, "Alpha")
    repo.appendSegment(a, TranscriptSegment(0, a, 0, 0, "rollback plan", "kế hoạch", null))
    repo.saveSpeaker(a, 0, SpeakerInfo("Sarah", isMe = true))
    repo.saveSummary(a, "Tóm tắt")
    val b = repo.startSession(5)
    repo.renameSession(b, "Beta")
    val before =
      listOf(
        repo.session(a).first(),
        repo.speakers(a).first(),
        repo.observeSummary(a).first()?.text,
      )
    repo.hideSession(a)
    out.add(repo.sessions("").first())
    out.add(repo.sessions("alpha").first())
    out.add(repo.sessions("rollback").first())
    out.add(repo.latestSession.first())
    out.add(repo.session(a).first())
    out.add(repo.searchSegments(a, "").first())
    out.add(repo.pendingDeletes())
    repo.saveSummary(a, "Tóm tắt")
    repo.restoreSession(a)
    out.add(
      before ==
        listOf(
          repo.session(a).first(),
          repo.speakers(a).first(),
          repo.observeSummary(a).first()?.text,
        )
    )
    repo.restoreSession(999)
    repo.hideSession(a)
    repo.deleteSession(a)
    repo.saveSummary(a, "Quá muộn")
    out.add(repo.session(a).first())
    out.add(repo.pendingDeletes())
    out.add(repo.sessions("").first())
    return out
  }

  @Test
  fun hideAndRestoreMatchBetweenRoomAndFake() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.inMemory(context)
    try {
      val room = hideScenario(RoomSessionRepository(db.sessionDao()))
      val fake = hideScenario(FakeSessionRepository.empty())
      assertEquals(fake, room)
      assertEquals(true, room[7])
      assertEquals(null, room[8])
    } finally {
      db.close()
    }
  }

  @Test
  fun roomMatchesFake() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.inMemory(context)
    try {
      val room = scenario(RoomSessionRepository(db.sessionDao()))
      val fake = scenario(FakeSessionRepository.empty())
      assertEquals(fake, room)
    } finally {
      db.close()
    }
  }

  private suspend fun countsScenario(repo: SessionRepository): List<Any?> {
    val id = repo.startSession(1000)
    for ((i, engine) in listOf(0 to CaptionSource.Online, 1 to CaptionSource.Online).withIndex()) {
      repo.appendSegment(
        id,
        TranscriptSegment(0, id, engine.first, i * 1000L, "e$i", "v$i", engine.second),
      )
    }
    repo.appendSegment(id, TranscriptSegment(0, id, 0, 3000, "e2", "v2", CaptionSource.Online))
    repo.appendSegment(id, TranscriptSegment(0, id, 0, 4000, "e3", "v3", CaptionSource.Offline))
    repo.appendSegment(id, TranscriptSegment(0, id, 1, 5000, "e4", "v4", CaptionSource.Offline))
    repo.finishSession(id, 1500)
    val out = mutableListOf<Any?>()
    out.add(repo.sessions("").first().single())
    out.add(repo.latestSession.first())
    out.add(repo.session(id).first()?.summary)
    repo.appendSegment(id, TranscriptSegment(0, id, 2, 6000, "e5", "v5", CaptionSource.Online))
    out.add(repo.session(id).first()?.summary)
    return out
  }

  @Test
  fun sessionCountsAndSpeakerCountMatch() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.inMemory(context)
    try {
      val room = countsScenario(RoomSessionRepository(db.sessionDao()))
      val fake = countsScenario(FakeSessionRepository.empty())
      assertEquals(fake, room)
      val s = room[0] as io.github.minhhoang2608.devcaption.domain.SessionSummary
      assertEquals(3, s.llmCalls)
      assertEquals(2, s.offlineCalls)
      assertEquals(2, s.speakerCount)
      assertEquals(1500, s.durationSec)
      assertEquals(room[0], room[1])
      assertEquals(room[0], room[2])
      assertEquals(
        3,
        (room[3] as io.github.minhhoang2608.devcaption.domain.SessionSummary).speakerCount,
      )
    } finally {
      db.close()
    }
  }
}
