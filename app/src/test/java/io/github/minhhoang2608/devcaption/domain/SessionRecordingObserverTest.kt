package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
}
