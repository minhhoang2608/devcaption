package io.github.minhhoang2608.devcaption.domain

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionSummarizer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionSummaryCoordinatorTest {
  /** Waits on [gate] (when set) and counts calls and the most that ran at once. */
  private class GatedSummarizer : SessionSummarizer {
    var gate: CompletableDeferred<Unit>? = null
    var failure: SummaryFailure? = null
    var throwing = false
    val seen = mutableListOf<SessionDetail>()
    private var running = 0
    var maxRunning = 0

    override suspend fun summarize(session: SessionDetail): SummarizeResult {
      seen += session
      running++
      maxRunning = maxOf(maxRunning, running)
      try {
        gate?.await()
        if (throwing) error("boom")
        return failure?.let { SummarizeResult.Failure(it) }
          ?: SummarizeResult.Success("tóm tắt ${seen.size}")
      } finally {
        running--
      }
    }
  }

  private suspend fun FakeSessionRepository.session(vararg texts: String): Long {
    val id = startSession(0)
    texts.forEach { appendSegment(id, TranscriptSegment(0, id, 0, 0, it, null, null)) }
    finishSession(id, 10)
    return id
  }

  private suspend fun FakeSessionRepository.state(id: Long) = observeSummary(id).first()!!

  private fun TestScope.coordinator(repo: FakeSessionRepository, s: SessionSummarizer) =
    SessionSummaryCoordinator(repo, s, backgroundScope)

  @Test
  fun `a stopped session with captions ends READY after one call`() = runTest {
    val repo = FakeSessionRepository.empty()
    val fake = FakeSessionSummarizer()
    val id = repo.session("hello")
    coordinator(repo, fake).onSessionStopped(id)
    runCurrent()
    assertEquals(SummaryStatus.READY, repo.state(id).status)
    assertEquals(FakeSessionSummarizer.FIXTURE_TEXT, repo.state(id).text)
    assertEquals(1, fake.calls.size)
  }

  @Test
  fun `a session without captions is not summarised`() = runTest {
    val repo = FakeSessionRepository.empty()
    val fake = FakeSessionSummarizer()
    val id = repo.session()
    val c = coordinator(repo, fake)
    c.onSessionStopped(id)
    c.retry(id)
    runCurrent()
    assertEquals(SummaryStatus.NONE, repo.state(id).status)
    assertEquals(0, fake.calls.size)
  }

  @Test
  fun `the trigger returns at once and the run is pending until released`() = runTest {
    val repo = FakeSessionRepository.empty()
    val s = GatedSummarizer().apply { gate = CompletableDeferred() }
    val id = repo.session("hello")
    coordinator(repo, s).onSessionStopped(id)
    runCurrent()
    assertEquals(SummaryStatus.PENDING, repo.state(id).status)
    s.gate!!.complete(Unit)
    runCurrent()
    assertEquals(SummaryStatus.READY, repo.state(id).status)
  }

  @Test
  fun `closing the sheet does not cancel the run`() = runTest {
    val repo = FakeSessionRepository.empty()
    val s = GatedSummarizer().apply { gate = CompletableDeferred() }
    val id = repo.session("hello")
    coordinator(repo, s).onSessionStopped(id)
    val sheet = launch { repo.observeSummary(id).collect {} }
    runCurrent()
    sheet.cancel()
    s.gate!!.complete(Unit)
    runCurrent()
    assertEquals(SummaryStatus.READY, repo.state(id).status)
  }

  @Test
  fun `failure keeps the session and retry recovers`() = runTest {
    val repo = FakeSessionRepository.empty()
    val fake = FakeSessionSummarizer().apply { failure = SummaryFailure.NO_NETWORK }
    val id = repo.session("hello")
    val c = coordinator(repo, fake)
    c.onSessionStopped(id)
    runCurrent()
    assertEquals(SummaryStatus.FAILED, repo.state(id).status)
    assertEquals(SummaryFailure.NO_NETWORK, repo.state(id).errorReason)
    assertEquals(1, repo.session(id).first()!!.segments.size)

    fake.failure = null
    repo.observeSummary(id).test {
      assertEquals(SummaryStatus.FAILED, awaitItem()!!.status)
      c.retry(id)
      assertEquals(SummaryStatus.PENDING, awaitItem()!!.status)
      assertEquals(SummaryStatus.READY, awaitItem()!!.status)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `retry does nothing for a READY summary`() = runTest {
    val repo = FakeSessionRepository.empty()
    val fake = FakeSessionSummarizer()
    val id = repo.session("hello")
    val c = coordinator(repo, fake)
    c.onSessionStopped(id)
    runCurrent()
    c.retry(id)
    runCurrent()
    assertEquals(1, fake.calls.size)
  }

  @Test
  fun `retry picks up a stale PENDING row`() = runTest {
    val repo = FakeSessionRepository.empty()
    val fake = FakeSessionSummarizer()
    val id = repo.session("hello")
    repo.setSummaryPending(id)
    coordinator(repo, fake).retry(id)
    runCurrent()
    assertEquals(SummaryStatus.READY, repo.state(id).status)
  }

  @Test
  fun `continuing a session regenerates from all captions and keeps old text meanwhile`() =
    runTest {
      val repo = FakeSessionRepository.empty()
      val s = GatedSummarizer()
      val id = repo.session("one", "two")
      val c = coordinator(repo, s)
      c.onSessionStopped(id)
      runCurrent()
      assertEquals("tóm tắt 1", repo.state(id).text)

      s.gate = CompletableDeferred()
      repo.appendSegment(id, TranscriptSegment(0, id, 0, 0, "three", null, null))
      c.onSessionStopped(id)
      runCurrent()
      assertEquals(SummaryStatus.PENDING, repo.state(id).status)
      assertEquals("tóm tắt 1", repo.state(id).text)
      s.gate!!.complete(Unit)
      runCurrent()
      assertEquals(3, s.seen.last().segments.size)
      assertEquals("tóm tắt 2", repo.state(id).text)
    }

  @Test
  fun `two stops during a run call the model once when nothing changed`() = runTest {
    val repo = FakeSessionRepository.empty()
    val s = GatedSummarizer().apply { gate = CompletableDeferred() }
    val id = repo.session("hello")
    val c = coordinator(repo, s)
    c.onSessionStopped(id)
    runCurrent()
    c.onSessionStopped(id)
    runCurrent()
    s.gate!!.complete(Unit)
    runCurrent()
    assertEquals(1, s.seen.size)
    assertEquals(1, s.maxRunning)
  }

  @Test
  fun `a caption added during a run gives exactly one more call, in sequence`() = runTest {
    val repo = FakeSessionRepository.empty()
    val s = GatedSummarizer().apply { gate = CompletableDeferred() }
    val id = repo.session("hello")
    val c = coordinator(repo, s)
    c.onSessionStopped(id)
    runCurrent()
    repo.appendSegment(id, TranscriptSegment(0, id, 0, 0, "more", null, null))
    c.onSessionStopped(id)
    runCurrent()
    s.gate!!.complete(Unit)
    runCurrent()
    assertEquals(2, s.seen.size)
    assertEquals(1, s.maxRunning)
    assertEquals(2, s.seen.last().segments.size)
    assertEquals(SummaryStatus.READY, repo.state(id).status)
  }

  @Test
  fun `an exception becomes FAILED API_ERROR`() = runTest {
    val repo = FakeSessionRepository.empty()
    val s = GatedSummarizer().apply { throwing = true }
    val id = repo.session("hello")
    coordinator(repo, s).onSessionStopped(id)
    runCurrent()
    assertEquals(SummaryStatus.FAILED, repo.state(id).status)
    assertEquals(SummaryFailure.API_ERROR, repo.state(id).errorReason)
  }

  @Test
  fun `cancelling the scope is not stored as a failure`() = runTest {
    val repo = FakeSessionRepository.empty()
    val s = GatedSummarizer().apply { gate = CompletableDeferred() }
    val id = repo.session("hello")
    val job = launch { SessionSummaryCoordinator(repo, s, this).onSessionStopped(id) }
    runCurrent()
    job.cancel()
    runCurrent()
    assertTrue(repo.state(id).status != SummaryStatus.FAILED)
  }

  @Test
  fun `an unfiltered summary is stored without its empty groups`() = runTest {
    val repo = FakeSessionRepository.empty()
    val raw =
      object : SessionSummarizer {
        override suspend fun summarize(session: SessionDetail) =
          SummarizeResult.Success(
            "**Các ý chính:**\n* A\n4. Câu hỏi còn mở\nKhông có câu hỏi nào được nêu rõ."
          )
      }
    val id = repo.session("hello")
    coordinator(repo, raw).onSessionStopped(id)
    runCurrent()
    assertEquals("**Các ý chính:**\n* A", repo.state(id).text)
  }

  @Test
  fun `the filtered text is stored again after more captions`() = runTest {
    val repo = FakeSessionRepository.empty()
    val raw =
      RawSummarizer("**Các ý chính:**\n* A\n4. Câu hỏi còn mở\nKhông có câu hỏi nào được nêu bật.")
    val id = repo.session("hello")
    val c = coordinator(repo, raw)
    c.onSessionStopped(id)
    runCurrent()
    repo.appendSegment(id, TranscriptSegment(0, id, 0, 0, "more", null, null))
    c.onSessionStopped(id)
    runCurrent()
    assertEquals(2, raw.calls)
    assertEquals("**Các ý chính:**\n* A", repo.state(id).text)
  }

  @Test
  fun `the filtered text is stored after retry from FAILED`() = runTest {
    val repo = FakeSessionRepository.empty()
    val raw =
      RawSummarizer("**Các ý chính:**\n* A\n4) Câu hỏi còn mở:\nKhông có câu hỏi nào được nêu rõ.")
    raw.failFirst = true
    val id = repo.session("hello")
    val c = coordinator(repo, raw)
    c.onSessionStopped(id)
    runCurrent()
    assertEquals(SummaryStatus.FAILED, repo.state(id).status)
    c.retry(id)
    runCurrent()
    assertEquals(SummaryStatus.READY, repo.state(id).status)
    assertEquals("**Các ý chính:**\n* A", repo.state(id).text)
  }

  private class RawSummarizer(private val reply: String) : SessionSummarizer {
    var calls = 0
    var failFirst = false

    override suspend fun summarize(session: SessionDetail): SummarizeResult {
      calls++
      return if (failFirst && calls == 1) SummarizeResult.Failure(SummaryFailure.API_ERROR)
      else SummarizeResult.Success(reply)
    }
  }
}
