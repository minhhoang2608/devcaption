package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.CaptionBatch
import io.github.minhhoang2608.devcaption.domain.LiveContext
import io.github.minhhoang2608.devcaption.domain.LiveSentence
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSource
import io.github.minhhoang2608.devcaption.domain.LiveTranslation
import io.github.minhhoang2608.devcaption.domain.LiveTranslator
import io.github.minhhoang2608.devcaption.domain.SessionRecorder
import io.github.minhhoang2608.devcaption.domain.SessionRecordingObserver
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.TranscriptSegment
import io.github.minhhoang2608.devcaption.domain.virtualClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The real controller with the recorder, as in the app; every translation takes 2 seconds. */
@OptIn(ExperimentalCoroutinesApi::class)
class RealLiveSessionControllerRecordingTest {
  private object SlowTranslator : LiveTranslator {
    override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
      delay(2_000)
      return LiveTranslation(batch.sentences.map { LiveSentence(it, "vi:$it") }, LiveSource.Online)
    }
  }

  private object NoopLauncher : LiveServiceLauncher {
    override fun startService() = Unit

    override fun stopService() = Unit
  }

  /** The n-th session says "Sentence n." after one second, then starts a sentence. */
  private fun TestScope.recordedController(repo: FakeSessionRepository): RealLiveSessionController {
    var sessions = 0
    val c =
      RealLiveSessionController(
        FakeAudioSource(),
        {
          sessions++
          FakeSpeechEngine(
            listOf(
              FakeSpeechEngine.Step(1_000, SpeechEvent.Final("Sentence $sessions.", 0)),
              FakeSpeechEngine.Step(3_500, SpeechEvent.Interim("Unfinished $sessions")),
              FakeSpeechEngine.Step(600_000, SpeechEvent.Interim("never")),
            )
          )
        },
        SlowTranslator,
        FakeRateLimiter(),
        NoopLauncher,
        this,
        FakeUsageCounter(),
        virtualClock(),
        FakeSettingsRepository(),
        { testScheduler.currentTime },
        sessions = repo,
      )
    SessionRecordingObserver(
        c.state,
        c::sessionCaptions,
        c.sessionNumber,
        c.continuedSessionId,
        repo,
        { SessionRecorder(repo, virtualClock()) { "Phiên $it" } },
        backgroundScope,
      )
      .start()
    runCurrent()
    return c
  }

  private suspend fun FakeSessionRepository.segments(id: Long): List<TranscriptSegment> =
    session(id).first()!!.segments

  @Test
  fun stopWhileTranslating_storesTheTranslationOnceItArrives() = runTest {
    val repo = FakeSessionRepository.empty()
    val c = recordedController(repo)
    c.start()
    advanceTimeBy(5_000)
    c.stop()
    runCurrent()
    val id = repo.sessions("").first().single().id
    assertEquals(
      listOf("Sentence 1." to "vi:Sentence 1.", "Unfinished 1" to null),
      repo.segments(id).map { it.textEn to it.textVi },
    )

    advanceTimeBy(2_001)
    runCurrent()
    // The service calls stop() once more when it is destroyed.
    c.stop()
    runCurrent()
    assertEquals(
      listOf("Sentence 1." to "vi:Sentence 1.", "Unfinished 1" to "vi:Unfinished 1"),
      repo.segments(id).map { it.textEn to it.textVi },
    )
    assertEquals(5, repo.session(id).first()!!.summary.durationSec)
  }

  @Test
  fun startBeforeTheTranslationArrives_neverMixesTheSessions() = runTest {
    val repo = FakeSessionRepository.empty()
    val c = recordedController(repo)
    c.start()
    advanceTimeBy(1_500)
    c.stop()
    runCurrent()
    val first = repo.sessions("").first().single().id
    c.start()
    advanceTimeBy(4_000)
    runCurrent()
    c.stop()
    advanceTimeBy(5_000)
    runCurrent()

    val second = repo.sessions("").first().map { it.id }.single { it != first }
    assertEquals(
      listOf("Sentence 1." to "vi:Sentence 1."),
      repo.segments(first).map { it.textEn to it.textVi },
    )
    assertEquals(
      listOf("Sentence 2." to "vi:Sentence 2."),
      repo.segments(second).map { it.textEn to it.textVi },
    )
  }

  @Test
  fun continueBeforeTheTranslationArrives_neverMixesTheSessions() = runTest {
    val repo = FakeSessionRepository.empty()
    val older = repo.startSession(1_000)
    repo.finishSession(older, 30)
    val c = recordedController(repo)
    c.start()
    advanceTimeBy(1_500)
    c.stop()
    runCurrent()
    val stopped = repo.sessions("").first().map { it.id }.single { it != older }
    c.continueSession(older)
    advanceTimeBy(4_000)
    runCurrent()
    c.stop()
    advanceTimeBy(5_000)
    runCurrent()

    assertEquals(
      listOf("Sentence 1." to "vi:Sentence 1."),
      repo.segments(stopped).map { it.textEn to it.textVi },
    )
    assertEquals(
      listOf("Sentence 2." to "vi:Sentence 2."),
      repo.segments(older).map { it.textEn to it.textVi },
    )
  }

  @Test
  fun continueBeforeTheTranslationArrives_storesItInTheStoppedSession() = runTest {
    val repo = FakeSessionRepository.empty()
    val older = repo.startSession(1_000)
    repo.finishSession(older, 30)
    val c = recordedController(repo)
    c.start()
    advanceTimeBy(1_500)
    c.stop()
    runCurrent()
    val stopped = repo.sessions("").first().map { it.id }.single { it != older }
    c.continueSession(older)
    advanceTimeBy(4_000)
    runCurrent()
    c.stop()
    advanceTimeBy(5_000)
    runCurrent()

    assertEquals(
      listOf("Sentence 1." to "vi:Sentence 1."),
      repo.segments(stopped).map { it.textEn to it.textVi },
    )
    assertEquals(
      listOf("Sentence 2." to "vi:Sentence 2."),
      repo.segments(older).map { it.textEn to it.textVi },
    )
  }

  @Test
  fun startBeforeTheTranslationArrives_storesItInTheStoppedSession() = runTest {
    val repo = FakeSessionRepository.empty()
    val c = recordedController(repo)
    c.start()
    advanceTimeBy(1_500)
    c.stop()
    runCurrent()
    val first = repo.sessions("").first().single().id
    c.start()
    advanceTimeBy(500)
    runCurrent()
    // The reply of the stopped session is still on its way.
    assertEquals(null, repo.segments(first).single().textVi)
    advanceTimeBy(4_000)
    runCurrent()
    c.stop()
    advanceTimeBy(5_000)
    runCurrent()

    assertEquals(
      listOf("Sentence 1." to "vi:Sentence 1."),
      repo.segments(first).map { it.textEn to it.textVi },
    )
  }

  @Test
  fun stopAndStartAtOnce_recordsBothSessions() = runTest {
    val repo = FakeSessionRepository.empty()
    val c = recordedController(repo)
    c.start()
    advanceTimeBy(4_000)
    c.stop()
    c.start()
    advanceTimeBy(4_000)
    c.stop()
    advanceTimeBy(5_000)
    runCurrent()

    val stored = repo.sessions("").first().sortedBy { it.id }
    assertEquals(listOf(4, 4), stored.map { it.durationSec })
    assertEquals(
      listOf(listOf("Sentence 1." to "vi:Sentence 1."), listOf("Sentence 2." to "vi:Sentence 2.")),
      stored.map { s -> repo.segments(s.id).map { it.textEn to it.textVi } },
    )
  }

  @Test
  fun stopAndContinueAtOnce_recordsBothSessions() = runTest {
    val repo = FakeSessionRepository.empty()
    val older = repo.startSession(1_000)
    repo.finishSession(older, 30)
    val c = recordedController(repo)
    c.start()
    advanceTimeBy(4_000)
    c.stop()
    c.continueSession(older)
    advanceTimeBy(4_000)
    c.stop()
    advanceTimeBy(5_000)
    runCurrent()

    val stopped = repo.sessions("").first().single { it.id != older }
    assertEquals(4, stopped.durationSec)
    assertEquals(
      listOf("Sentence 1." to "vi:Sentence 1."),
      repo.segments(stopped.id).map { it.textEn to it.textVi },
    )
    assertEquals(34, repo.session(older).first()!!.summary.durationSec)
    assertEquals(
      listOf("Sentence 2." to "vi:Sentence 2."),
      repo.segments(older).map { it.textEn to it.textVi },
    )
  }

  @Test
  fun sessionCaptions_deliversTheLateReplyThenCompletes() = runTest {
    val c = recordedController(FakeSessionRepository.empty())
    c.start()
    advanceTimeBy(1_500)
    c.stop()
    val first = c.sessionNumber.value
    c.start()
    val second = c.sessionNumber.value
    var firstLast = emptyList<io.github.minhhoang2608.devcaption.domain.Caption>()
    var firstDone = false
    backgroundScope.launch {
      c.sessionCaptions(first).collect { firstLast = it }
      firstDone = true
    }
    advanceTimeBy(500)
    runCurrent()
    assertEquals(false, firstDone)
    advanceTimeBy(4_000)
    runCurrent()
    c.stop()
    advanceTimeBy(5_000)
    runCurrent()

    assertTrue(firstDone)
    assertEquals(listOf("vi:Sentence 1."), firstLast.mapNotNull { it.vietnamese })
    assertTrue(c.sessionCaptions(second).first().none { it.english == "Sentence 1." })
    assertTrue(c.sessionCaptions(99).toList().isEmpty())
  }
}
