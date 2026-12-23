package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeSessionRepositoryTest {
  private fun seg(start: Long, en: String, vi: String?, engine: CaptionSource?) =
    TranscriptSegment(0, 0, 1, start, en, vi, engine)

  @Test
  fun finishedSessionListsSummaryWithDerivedCounts() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.startSession(1000)
    repo.appendSegment(id, seg(0, "a", "b", CaptionSource.Online))
    val pending = repo.appendSegment(id, seg(1, "c", null, null))
    repo.finishSession(id, 1500)
    var s = repo.sessions("").first().single()
    assertEquals(1500, s.durationSec)
    assertEquals(1, s.llmCalls)
    assertEquals(0, s.offlineCalls)
    repo.updateSegmentTranslation(pending, "d", CaptionSource.Offline)
    s = repo.sessions("").first().single()
    assertEquals(1, s.offlineCalls)
  }

  @Test
  fun renameIsReflected() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.startSession(1)
    repo.sessions("").test {
      assertEquals("", awaitItem()[0].title)
      repo.renameSession(id, "Sprint planning")
      assertEquals("Sprint planning", awaitItem()[0].title)
    }
  }

  @Test
  fun sessionReturnsSegmentsOrderedByStartMs() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.startSession(1)
    repo.appendSegment(id, seg(5000, "late", "muộn", CaptionSource.Online))
    repo.appendSegment(id, seg(1000, "early", "sớm", CaptionSource.Online))
    val d = repo.session(id).first()!!
    assertEquals(listOf(1000L, 5000L), d.segments.map { it.startMs })
    assertEquals(listOf("early", "late"), d.segments.map { it.textEn })
    assertEquals("sớm", d.segments[0].textVi)
    assertEquals(1, d.segments[0].speakerIndex)
    assertNull(repo.session(999).first())
  }

  @Test
  fun searchFixtureByEnglishAndFoldedVietnamese() = runTest {
    val repo = FakeSessionRepository()
    for (q in listOf("rollback", "trien khai", "TRIỂN KHAI")) {
      assertEquals(listOf("Sprint planning"), repo.sessions(q).first().map { it.title })
    }
    assertTrue(repo.sessions("kubernetes").first().isEmpty())
    val hits = repo.searchSegments(1, "trien khai").first()
    assertEquals(listOf("We deploy to staging on Friday."), hits.map { it.textEn })
  }

  @Test
  fun segmentVisibleBeforeFinish() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.startSession(1)
    repo.appendSegment(id, seg(0, "hello", null, null))
    val d = repo.session(id).first()!!
    assertEquals(1, d.segments.size)
    assertEquals(0, d.summary.durationSec)
  }

  @Test
  fun newestFirstAndDeleteDropsSegments() = runTest {
    val repo = FakeSessionRepository.empty()
    val old = repo.startSession(1)
    val new = repo.startSession(2)
    repo.appendSegment(old, seg(0, "x", null, null))
    assertEquals(listOf(new, old), repo.sessions("").first().map { it.id })
    repo.deleteSession(old)
    assertEquals(listOf(new), repo.sessions("").first().map { it.id })
    assertTrue(repo.searchSegments(old, "").first().isEmpty())
  }

  @Test
  fun latestSession_nullWhenEmpty_thenNewest_updatesOnInsertAndDelete() = runTest {
    val repo = FakeSessionRepository.empty()
    assertNull(repo.latestSession.first())
    val a = repo.startSession(1000)
    assertEquals(a, repo.latestSession.first()!!.id)
    val b = repo.startSession(2000)
    assertEquals(b, repo.latestSession.first()!!.id)
    val c = repo.startSession(2000)
    assertEquals(c, repo.latestSession.first()!!.id)
    repo.deleteSession(c)
    assertEquals(b, repo.latestSession.first()!!.id)
    repo.deleteSession(b)
    repo.deleteSession(a)
    assertNull(repo.latestSession.first())
  }
}
