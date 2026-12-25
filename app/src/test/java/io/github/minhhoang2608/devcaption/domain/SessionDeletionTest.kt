package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionDeletionTest {
  private suspend fun FakeSessionRepository.add(title: String): Long {
    val id = startSession(1)
    renameSession(id, title)
    appendSegment(id, TranscriptSegment(0, id, 0, 0, "hello", null, null))
    saveSpeaker(id, 0, SpeakerInfo("Sarah", isMe = true))
    saveSummary(id, "Tóm tắt")
    return id
  }

  @Test
  fun `hidden session disappears at once and is deleted after the undo time`() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.add("A")
    val deletion = SessionDeletion(repo, MutableStateFlow(null), 5_000, backgroundScope)

    assertTrue(deletion.hide(id))
    assertEquals(emptyList<SessionSummary>(), repo.sessions("").first())
    assertEquals(listOf(id), repo.pendingDeletes())

    advanceTimeBy(4_999)
    runCurrent()
    assertEquals(listOf(id), repo.pendingDeletes())
    advanceTimeBy(2)
    runCurrent()
    assertEquals(emptyList<Long>(), repo.pendingDeletes())
    assertNull(repo.session(id).first())
    assertNull(repo.observeSummary(id).first())
    assertEquals(emptyMap<Int, SpeakerInfo>(), repo.speakers(id).first())
  }

  @Test
  fun `undo before the timeout restores everything unchanged`() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.add("A")
    val before = repo.session(id).first()
    val deletion = SessionDeletion(repo, MutableStateFlow(null), 5_000, backgroundScope)

    deletion.hide(id)
    advanceTimeBy(1_000)
    deletion.undo(id)
    advanceTimeBy(10_000)
    runCurrent()

    assertEquals(before, repo.session(id).first())
    assertEquals(SpeakerInfo("Sarah", isMe = true), repo.speakers(id).first()[0])
    assertEquals("Tóm tắt", repo.observeSummary(id).first()?.text)
  }

  @Test
  fun `hiding a second session commits the first at once`() = runTest {
    val repo = FakeSessionRepository.empty()
    val a = repo.add("A")
    val b = repo.add("B")
    val deletion = SessionDeletion(repo, MutableStateFlow(null), 5_000, backgroundScope)

    deletion.hide(a)
    deletion.hide(b)
    assertNull(repo.observeSummary(a).first())
    assertNotNull(repo.observeSummary(b).first())
    deletion.undo(a) // no longer pending: nothing comes back
    assertNull(repo.session(a).first())
    assertEquals(listOf(b), repo.pendingDeletes())
  }

  @Test
  fun `the recording session cannot be hidden, even when paused`() = runTest {
    val repo = FakeSessionRepository.empty()
    val id = repo.add("A")
    val recording = MutableStateFlow<Long?>(id)
    val deletion = SessionDeletion(repo, recording, 5_000, backgroundScope)

    assertFalse(deletion.hide(id))
    advanceTimeBy(10_000)
    runCurrent()
    assertNotNull(repo.session(id).first())

    recording.value = null
    assertTrue(deletion.hide(id))
  }

  @Test
  fun `commitPending removes a hide left without a commit`() = runTest {
    val repo = FakeSessionRepository.empty()
    val a = repo.add("A")
    val b = repo.add("B")
    repo.hideSession(a)
    SessionDeletion(repo, MutableStateFlow(null), 5_000, backgroundScope).commitPending()

    assertEquals(emptyList<Long>(), repo.pendingDeletes())
    assertNull(repo.observeSummary(a).first())
    assertEquals(listOf(b), repo.sessions("").first().map { it.id })
  }

  @Test
  fun `a late summary keeps a hidden session hidden and never brings back a deleted one`() =
    runTest {
      val repo = FakeSessionRepository.empty()
      val id = repo.add("A")
      repo.hideSession(id)
      repo.saveSummary(id, "Muộn")
      assertNull(repo.session(id).first())
      repo.restoreSession(id)
      assertEquals("Muộn", repo.observeSummary(id).first()?.text)

      repo.hideSession(id)
      repo.deleteSession(id)
      repo.saveSummary(id, "Quá muộn")
      repo.saveSummaryFailure(id, SummaryFailure.API_ERROR)
      assertNull(repo.session(id).first())
      assertEquals(emptyList<SessionSummary>(), repo.sessions("").first())
    }
}
