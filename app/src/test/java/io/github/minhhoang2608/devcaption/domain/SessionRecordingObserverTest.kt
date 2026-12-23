package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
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
        captions,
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
        captions,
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
        captions,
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
          captions,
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
        MutableStateFlow(emptyList<Caption>()),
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
}
