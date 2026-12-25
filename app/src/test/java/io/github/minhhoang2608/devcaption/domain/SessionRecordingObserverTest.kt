package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionRecordingObserverTest {
  @Test
  fun `one session per listening run and pause counts toward duration`() = runTest {
    val repo = FakeSessionRepository.empty()
    val clock = virtualClock()
    val state = MutableStateFlow(ListenState.Idle)
    val captions = MutableStateFlow(emptyList<Caption>())
    val number = MutableStateFlow(1)
    SessionRecordingObserver(
        state,
        { n -> captions.takeWhile { number.value == n } },
        number,
        MutableStateFlow<Long?>(null),
        repo,
        { SessionRecorder(repo, clock) { "Phiên $it" } },
        backgroundScope,
      )
      .start()
    runCurrent()
    assertEquals(0, repo.sessions("").first().size)

    state.value = ListenState.Listening
    runCurrent()
    advanceTimeBy(60_000)
    state.value = ListenState.Paused
    runCurrent()
    advanceTimeBy(60_000)
    state.value = ListenState.Listening
    runCurrent()
    captions.value = listOf(Caption(1, 0, "hello", null, null, false))
    advanceTimeBy(30_000)
    runCurrent()
    assertEquals(1, repo.sessions("").first().size)

    state.value = ListenState.Idle
    runCurrent()
    val sessions = repo.sessions("").first()
    assertEquals(1, sessions.size)
    assertEquals(150, sessions[0].durationSec)
    assertEquals(1, repo.session(sessions[0].id).first()!!.segments.size)

    number.value = 2
    state.value = ListenState.Listening
    runCurrent()
    state.value = ListenState.Idle
    runCurrent()
    assertEquals(2, repo.sessions("").first().size)
  }

  @Test
  fun `listening again in the same session keeps one session row`() = runTest {
    val repo = FakeSessionRepository.empty()
    val clock = virtualClock()
    val state = MutableStateFlow(ListenState.Idle)
    val captions = MutableStateFlow(emptyList<Caption>())
    val number = MutableStateFlow(1)
    SessionRecordingObserver(
        state,
        { n -> captions.takeWhile { number.value == n } },
        number,
        MutableStateFlow<Long?>(null),
        repo,
        { SessionRecorder(repo, clock) { "Phiên $it" } },
        backgroundScope,
      )
      .start()
    state.value = ListenState.Listening
    runCurrent()
    captions.value = listOf(Caption(1, 0, "first run", null, null, false))
    advanceTimeBy(10_000)
    runCurrent()
    state.value = ListenState.Idle
    runCurrent()
    advanceTimeBy(60_000)
    state.value = ListenState.Listening
    runCurrent()
    advanceTimeBy(5_000)
    captions.value = captions.value + Caption(2, 1, "second run", null, null, false)
    runCurrent()
    advanceTimeBy(5_000)
    state.value = ListenState.Idle
    runCurrent()

    val session = repo.sessions("").first().single()
    // 10 s + 10 s of listening; the minute it was stopped does not count.
    assertEquals(20, session.durationSec)
    val segments = repo.session(session.id).first()!!.segments
    assertEquals(listOf("first run", "second run"), segments.map { it.textEn })
    assertEquals(listOf(0L, 15_000L), segments.map { it.startMs })
  }

  @Test
  fun `recordingSessionId follows start, pause, continue and stop`() = runTest {
    val repo = FakeSessionRepository.empty()
    val older = repo.startSession(1_000)
    repo.finishSession(older, 30)
    val clock = virtualClock()
    val state = MutableStateFlow(ListenState.Idle)
    val captions = MutableStateFlow(emptyList<Caption>())
    val number = MutableStateFlow(1)
    val continued = MutableStateFlow<Long?>(null)
    val observer =
      SessionRecordingObserver(
        state,
        { n -> captions.takeWhile { number.value == n } },
        number,
        continued,
        repo,
        { SessionRecorder(repo, clock) { "Phiên $it" } },
        backgroundScope,
      )
    observer.start()
    runCurrent()
    assertNull(observer.recordingSessionId.value)

    state.value = ListenState.Listening
    runCurrent()
    val first = observer.recordingSessionId.value
    assertNotNull(first)
    assertNotEquals(older, first)

    state.value = ListenState.Paused
    runCurrent()
    assertEquals(first, observer.recordingSessionId.value)

    state.value = ListenState.Idle
    runCurrent()
    assertNull(observer.recordingSessionId.value)

    number.value = 2
    continued.value = older
    state.value = ListenState.Listening
    runCurrent()
    assertEquals(older, observer.recordingSessionId.value)

    state.value = ListenState.Idle
    runCurrent()
    assertNull(observer.recordingSessionId.value)
  }

  @Test
  fun `continueSession appends segments to the older session without a new one`() = runTest {
    val repo = FakeSessionRepository.empty()
    val older = repo.startSession(1_000)
    repo.finishSession(older, 30)
    val newer = repo.startSession(2_000)
    repo.finishSession(newer, 10)
    val clock = virtualClock()
    val state = MutableStateFlow(ListenState.Idle)
    val captions = MutableStateFlow(emptyList<Caption>())
    val number = MutableStateFlow(0)
    val continued = MutableStateFlow<Long?>(null)
    SessionRecordingObserver(
        state,
        { n -> captions.takeWhile { number.value == n } },
        number,
        continued,
        repo,
        { SessionRecorder(repo, clock) { "Phiên $it" } },
        backgroundScope,
      )
      .start()
    number.value = 1
    continued.value = older
    state.value = ListenState.Listening
    runCurrent()
    advanceTimeBy(5_000)
    captions.value = listOf(Caption(1, 0, "more", null, null, false))
    runCurrent()
    advanceTimeBy(5_000)
    state.value = ListenState.Idle
    runCurrent()

    assertEquals(2, repo.sessions("").first().size)
    val detail = repo.session(older).first()!!
    assertEquals(listOf("more"), detail.segments.map { it.textEn })
    assertEquals(40, detail.summary.durationSec)
    assertEquals(0, repo.session(newer).first()!!.segments.size)
  }

  @Test
  fun `savedSessions reports a stopped session with captions after its duration is stored`() =
    runTest {
      val repo = FakeSessionRepository.empty()
      val clock = virtualClock()
      val state = MutableStateFlow(ListenState.Idle)
      val captions = MutableStateFlow(emptyList<Caption>())
      val number = MutableStateFlow(1)
      val observer =
        SessionRecordingObserver(
          state,
          { n -> captions.takeWhile { number.value == n } },
          number,
          MutableStateFlow<Long?>(null),
          repo,
          { SessionRecorder(repo, clock) { "Phiên $it" } },
          backgroundScope,
        )
      val saved = mutableListOf<SessionSummary>()
      backgroundScope.launch {
        observer.savedSessions.collect { saved += repo.session(it).first()!!.summary }
      }
      observer.start()
      runCurrent()

      // No caption: stored, but not reported.
      state.value = ListenState.Listening
      runCurrent()
      advanceTimeBy(10_000)
      state.value = ListenState.Idle
      runCurrent()
      assertEquals(1, repo.sessions("").first().size)
      assertEquals(emptyList<SessionSummary>(), saved)

      number.value = 2
      state.value = ListenState.Listening
      runCurrent()
      captions.value =
        listOf(
          Caption(1, 0, "hello", null, null, false),
          Caption(2, 1, "hi", null, null, false),
          Caption(3, 0, "bye", null, null, false),
        )
      runCurrent()
      advanceTimeBy(125_000)
      state.value = ListenState.Paused
      runCurrent()
      assertEquals(emptyList<SessionSummary>(), saved)
      state.value = ListenState.Idle
      runCurrent()
      assertEquals(1, saved.size)
      assertEquals(125, saved[0].durationSec)
      assertEquals(2, saved[0].speakerCount)
    }

  @Test
  fun `start after stop creates a new session id`() = runTest {
    val repo = FakeSessionRepository.empty()
    val clock = virtualClock()
    val state = MutableStateFlow(ListenState.Idle)
    val number = MutableStateFlow(1)
    SessionRecordingObserver(
        state,
        { _ -> MutableStateFlow(emptyList<Caption>()) },
        number,
        MutableStateFlow<Long?>(null),
        repo,
        { SessionRecorder(repo, clock) { "Phiên $it" } },
        backgroundScope,
      )
      .start()
    state.value = ListenState.Listening
    runCurrent()
    state.value = ListenState.Idle
    runCurrent()
    number.value = 2
    state.value = ListenState.Listening
    runCurrent()
    state.value = ListenState.Idle
    runCurrent()
    assertEquals(2, repo.sessions("").first().map { it.id }.distinct().size)
  }

  private class Rig(
    scope: TestScope,
    val repo: FakeSessionRepository,
    sessions: SessionRepository = repo,
  ) {
    val state = MutableStateFlow(ListenState.Idle)
    val captions = MutableStateFlow(emptyList<Caption>())
    val number = MutableStateFlow(0)
    val continued = MutableStateFlow<Long?>(null)
    val speakers = MutableStateFlow(emptyMap<Int, SpeakerInfo>())
    val observer =
      SessionRecordingObserver(
        state,
        { n -> captions.takeWhile { number.value == n } },
        number,
        continued,
        sessions,
        { SessionRecorder(sessions, scope.virtualClock(), speakers) { "Phiên $it" } },
        scope.backgroundScope,
      )

    init {
      observer.start()
    }

    /** Begins a session in the order of the real controller. */
    fun begin(continuedId: Long? = null) {
      speakers.value = emptyMap()
      captions.value = emptyList()
      continued.value = continuedId
      number.value += 1
      state.value = ListenState.Listening
    }
  }

  private val waiting = Caption(1, 0, "last words", null, null, false)
  private val translated = waiting.copy(vietnamese = "lời cuối", source = CaptionSource.Online)

  @Test
  fun `a translation that arrives after the stop is stored and the duration stays`() = runTest {
    val r = Rig(this, FakeSessionRepository.empty())
    val saved = mutableListOf<Int>()
    backgroundScope.launch {
      r.observer.savedSessions.collect { saved += r.repo.session(it).first()!!.summary.durationSec }
    }
    r.begin()
    runCurrent()
    advanceTimeBy(10_000)
    r.captions.value = listOf(waiting)
    runCurrent()
    // Stopped from the notification while paused.
    r.state.value = ListenState.Paused
    runCurrent()
    r.state.value = ListenState.Idle
    runCurrent()
    val id = r.repo.sessions("").first().single().id
    assertNull(r.repo.session(id).first()!!.segments.single().textVi)

    advanceTimeBy(4_000)
    r.captions.value = listOf(translated)
    runCurrent()
    val detail = r.repo.session(id).first()!!
    assertEquals("lời cuối", detail.segments.single().textVi)
    assertEquals(CaptionSource.Online, detail.segments.single().engine)
    assertEquals(10, detail.summary.durationSec)
    assertEquals(listOf(10), saved)
  }

  @Test
  fun `captions of the next session never reach the stopped one`() = runTest {
    val r = Rig(this, FakeSessionRepository.empty())
    r.begin()
    runCurrent()
    r.captions.value = listOf(waiting)
    runCurrent()
    r.state.value = ListenState.Idle
    runCurrent()
    val first = r.repo.sessions("").first().single().id

    // Caption ids start at 1 again in every session.
    r.begin()
    r.captions.value = listOf(translated.copy(english = "new session"))
    runCurrent()
    val second = r.repo.sessions("").first().map { it.id }.single { it != first }
    val old = r.repo.session(first).first()!!.segments.single()
    assertEquals("last words", old.textEn)
    assertNull(old.textVi)
    assertEquals(listOf("new session"), r.repo.session(second).first()!!.segments.map { it.textEn })
  }

  @Test
  fun `continuing another session leaves the stopped one alone`() = runTest {
    val repo = FakeSessionRepository.empty()
    val older = repo.startSession(1_000)
    repo.finishSession(older, 30)
    val r = Rig(this, repo)
    r.begin()
    runCurrent()
    r.captions.value = listOf(waiting)
    runCurrent()
    r.state.value = ListenState.Idle
    runCurrent()
    val stopped = repo.sessions("").first().map { it.id }.single { it != older }

    r.begin(continuedId = older)
    r.captions.value = listOf(translated.copy(english = "more"))
    runCurrent()
    val old = repo.session(stopped).first()!!.segments.single()
    assertEquals("last words", old.textEn)
    assertNull(old.textVi)
    assertEquals(listOf("more"), repo.session(older).first()!!.segments.map { it.textEn })
  }

  @Test
  fun `the next session resetting the speakers keeps the names of the stopped one`() = runTest {
    val r = Rig(this, FakeSessionRepository.empty())
    r.begin()
    runCurrent()
    r.speakers.value = mapOf(0 to SpeakerInfo("Sarah"))
    runCurrent()
    r.state.value = ListenState.Idle
    runCurrent()
    val id = r.repo.sessions("").first().single().id

    r.begin()
    runCurrent()
    assertEquals(mapOf(0 to SpeakerInfo("Sarah")), r.repo.speakers(id).first())
  }

  /** Creating a session takes 100 ms, as with a busy database. */
  private class SlowStartRepository(private val repo: FakeSessionRepository) :
    SessionRepository by repo {
    override suspend fun startSession(startedAtMillis: Long): Long {
      delay(100)
      return repo.startSession(startedAtMillis)
    }
  }

  private suspend fun FakeSessionRepository.ids() = sessions("").first().map { it.id }.sorted()

  private suspend fun FakeSessionRepository.english(id: Long) =
    session(id).first()!!.segments.map { it.textEn }

  private suspend fun FakeSessionRepository.duration(id: Long) =
    session(id).first()!!.summary.durationSec

  @Test
  fun `stop and start without a pause records both sessions`() = runTest {
    val r = Rig(this, FakeSessionRepository.empty())
    val saved = mutableListOf<Long>()
    backgroundScope.launch { r.observer.savedSessions.collect { saved += it } }
    r.begin()
    runCurrent()
    r.speakers.value = mapOf(0 to SpeakerInfo("Sarah"))
    r.captions.value = listOf(waiting)
    runCurrent()
    advanceTimeBy(10_000)

    // The observer does not run between these two.
    r.state.value = ListenState.Idle
    r.begin()
    runCurrent()
    r.captions.value = listOf(translated.copy(english = "new session"))
    runCurrent()
    advanceTimeBy(5_000)
    r.state.value = ListenState.Idle
    runCurrent()

    val (first, second) = r.repo.ids().also { assertEquals(2, it.size) }
    assertEquals(listOf("last words"), r.repo.english(first))
    assertEquals(listOf("new session"), r.repo.english(second))
    assertEquals(10, r.repo.duration(first))
    assertEquals(5, r.repo.duration(second))
    assertEquals(listOf(first, second), saved)
    // The start resets the speakers before the first session is closed.
    assertEquals(mapOf(0 to SpeakerInfo("Sarah")), r.repo.speakers(first).first())
  }

  @Test
  fun `stop and continue without a pause records both sessions`() = runTest {
    val repo = FakeSessionRepository.empty()
    val older = repo.startSession(1_000)
    repo.finishSession(older, 30)
    val r = Rig(this, repo)
    r.begin()
    runCurrent()
    r.captions.value = listOf(waiting)
    runCurrent()
    advanceTimeBy(10_000)

    r.state.value = ListenState.Idle
    r.begin(continuedId = older)
    runCurrent()
    r.captions.value = listOf(translated.copy(english = "more"))
    runCurrent()
    advanceTimeBy(5_000)
    r.state.value = ListenState.Idle
    runCurrent()

    val stopped = repo.ids().single { it != older }
    assertEquals(listOf("last words"), repo.english(stopped))
    assertEquals(listOf("more"), repo.english(older))
    assertEquals(10, repo.duration(stopped))
    assertEquals(35, repo.duration(older))
  }

  @Test
  fun `stop and start while a session is being created keeps the captions apart`() = runTest {
    val repo = FakeSessionRepository.empty()
    val r = Rig(this, repo, SlowStartRepository(repo))
    r.begin()
    runCurrent()
    advanceTimeBy(50)
    r.state.value = ListenState.Idle
    r.begin()
    r.captions.value = listOf(translated.copy(english = "new session"))
    advanceTimeBy(1_000)
    runCurrent()

    val (first, second) = repo.ids().also { assertEquals(2, it.size) }
    assertEquals(emptyList<String>(), repo.english(first))
    assertEquals(listOf("new session"), repo.english(second))
  }

  @Test
  fun `a session that ends while the one before is being created is recorded`() = runTest {
    val repo = FakeSessionRepository.empty()
    val r = Rig(this, repo, SlowStartRepository(repo))
    r.begin()
    runCurrent()
    r.state.value = ListenState.Idle
    runCurrent()
    r.begin()
    runCurrent()
    r.captions.value = listOf(translated.copy(english = "short session"))
    r.state.value = ListenState.Idle
    advanceTimeBy(1_000)
    runCurrent()

    val (first, second) = repo.ids().also { assertEquals(2, it.size) }
    assertEquals(emptyList<String>(), repo.english(first))
    assertEquals(listOf("short session"), repo.english(second))
  }

  @Test
  fun `a translation of the stopped session that arrives after the next start is stored in it`() =
    runTest {
      val repo = FakeSessionRepository.empty()
      val state = MutableStateFlow(ListenState.Idle)
      val number = MutableStateFlow(0)
      val feeds =
        mapOf(
          1 to MutableStateFlow(emptyList<Caption>()),
          2 to MutableStateFlow(emptyList<Caption>()),
        )
      val ends = mapOf(1 to MutableStateFlow(false), 2 to MutableStateFlow(false))
      SessionRecordingObserver(
          state,
          { n ->
            combine(feeds.getValue(n), ends.getValue(n)) { list, end -> list to end }
              .transformWhile {
                emit(it.first)
                !it.second
              }
          },
          number,
          MutableStateFlow<Long?>(null),
          repo,
          { SessionRecorder(repo, virtualClock()) { "Phiên $it" } },
          backgroundScope,
        )
        .start()
      number.value = 1
      state.value = ListenState.Listening
      runCurrent()
      feeds.getValue(1).value = listOf(waiting)
      runCurrent()
      state.value = ListenState.Idle
      runCurrent()
      // The next session begins before the reply of the first arrives.
      number.value = 2
      state.value = ListenState.Listening
      runCurrent()
      feeds.getValue(1).value = listOf(translated)
      feeds.getValue(2).value = listOf(waiting.copy(english = "second"))
      ends.getValue(1).value = true
      runCurrent()
      // The old reader has ended: reused ids never touch the old segments again.
      feeds.getValue(1).value = listOf(translated.copy(vietnamese = "late"))
      runCurrent()

      val (first, second) = repo.sessions("").first().map { it.id }.sorted()
      assertEquals(
        listOf("last words" to "lời cuối"),
        repo.session(first).first()!!.segments.map { it.textEn to it.textVi },
      )
      assertEquals(listOf("second"), repo.session(second).first()!!.segments.map { it.textEn })
    }

  @Test
  fun `the saved callback fires once per stop with captions and never without`() = runTest {
    val repo = FakeSessionRepository.empty()
    val clock = virtualClock()
    val state = MutableStateFlow(ListenState.Idle)
    val captions = MutableStateFlow(emptyList<Caption>())
    val number = MutableStateFlow(1)
    val saved = mutableListOf<Long>()
    SessionRecordingObserver(
        state,
        { n -> captions.takeWhile { number.value == n } },
        number,
        MutableStateFlow<Long?>(null),
        repo,
        { SessionRecorder(repo, clock) { "Phiên $it" } },
        backgroundScope,
        onSessionSaved = { saved += it },
      )
      .start()
    state.value = ListenState.Listening
    runCurrent()
    state.value = ListenState.Idle
    runCurrent()
    assertEquals(emptyList<Long>(), saved)

    number.value = 2
    state.value = ListenState.Listening
    runCurrent()
    captions.value = listOf(Caption(1, 0, "hello", null, null, false))
    runCurrent()
    state.value = ListenState.Idle
    runCurrent()
    assertEquals(listOf(repo.latestSession.first()!!.id), saved)
  }
}
