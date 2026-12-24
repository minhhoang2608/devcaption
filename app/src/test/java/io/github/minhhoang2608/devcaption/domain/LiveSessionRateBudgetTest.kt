package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveSessionRateBudgetTest {
  private class Translator(val now: () -> Long) : LiveTranslator {
    val calls = mutableListOf<Pair<Long, CaptionBatch>>()

    override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
      val online = batch.engine == CaptionEngine.Llm
      if (online) {
        calls += now() to batch
        delay(900)
      }
      return LiveTranslation(
        batch.sentences.map { LiveSentence(it, "vi:$it") },
        if (online) LiveSource.Online else LiveSource.Offline,
        warning = if (online) null else LiveWarning.PerMinuteLimit,
      )
    }
  }

  private fun TestScope.setup(
    limiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter()
  ): Setup {
    val translator = Translator { currentTime }
    val flow = MutableSharedFlow<SpeechEvent>()
    val queue =
      CaptionQueue(
        limiter,
        maxSentences = 3,
        instantWhileAbove = 4,
        instantOf = { Instant.ofEpochMilli(it) },
      )
    val session = LiveSession(flow, translator, queue, backgroundScope) { currentTime }
    runCurrent()
    return Setup(flow, translator, session, limiter)
  }

  private class Setup(
    val flow: MutableSharedFlow<SpeechEvent>,
    val translator: Translator,
    val session: LiveSession,
    val limiter: SlidingWindowRateLimiter,
  )

  @Test
  fun continuous_speech_for_five_minutes_stays_online() = runTest {
    val s = setup()
    repeat(80) { i ->
      s.flow.emit(SpeechEvent.Final("Sentence number $i is spoken here.", 0))
      advanceTimeBy(3_500)
    }
    advanceTimeBy(10_000)
    val captions = s.session.captions.value
    assertEquals(80, captions.size)
    assertTrue(captions.none { it.offlineReason == LiveWarning.PerMinuteLimit })
    val times = s.translator.calls.map { it.first }
    times.forEach { t -> assertTrue(times.count { it >= t && it < t + 60_000 } <= 18) }
  }

  @Test
  fun plenty_of_budget_sends_each_card_at_once() = runTest {
    val s = setup()
    s.flow.emit(SpeechEvent.Final("First one.", 0))
    runCurrent()
    assertEquals(1, s.translator.calls.size)
    assertEquals(0L, s.translator.calls[0].first)
    assertEquals(listOf("First one."), s.translator.calls[0].second.sentences)
  }

  @Test
  fun low_budget_groups_finals_of_one_speaker() = runTest {
    val limiter = SlidingWindowRateLimiter()
    repeat(14) { limiter.tryAcquire(Instant.ofEpochMilli(0)) }
    val s = setup(limiter)
    s.flow.emit(SpeechEvent.Final("One.", 0))
    advanceTimeBy(500)
    s.flow.emit(SpeechEvent.Final("Two.", 0))
    advanceTimeBy(500)
    s.flow.emit(SpeechEvent.Final("Three from another.", 1))
    advanceTimeBy(5_000)
    val batches = s.translator.calls.map { it.second.sentences }
    assertEquals(listOf(listOf("One.", "Two."), listOf("Three from another.")), batches)
  }

  @Test
  fun card_sent_offline_by_the_limit_is_retried_online_when_a_slot_frees() = runTest {
    val limiter = SlidingWindowRateLimiter()
    repeat(18) { limiter.tryAcquire(Instant.ofEpochMilli(0)) }
    val s = setup(limiter)
    advanceTimeBy(1_000)
    s.flow.emit(SpeechEvent.Final("Hello there.", 0))
    advanceTimeBy(5_000)
    val offline = s.session.captions.value.single()
    assertEquals(CaptionSource.Offline, offline.source)
    assertEquals(LiveWarning.PerMinuteLimit, offline.offlineReason)
    // The slots free at 60 s, but the card is older than 30 s by then: no retry.
    advanceTimeBy(70_000)
    assertEquals(CaptionSource.Offline, s.session.captions.value.single().source)
    assertTrue(s.translator.calls.isEmpty())
  }

  @Test
  fun fresh_offline_card_goes_online_and_newest_first() = runTest {
    val limiter = SlidingWindowRateLimiter()
    // Slots taken at 0 s..5 s so they free while the cards are still fresh.
    repeat(18) { limiter.tryAcquire(Instant.ofEpochMilli(-45_000)) }
    val s = setup(limiter)
    advanceTimeBy(1_000)
    s.flow.emit(SpeechEvent.Final("Older.", 0))
    advanceTimeBy(1_000)
    s.flow.emit(SpeechEvent.Final("Newer.", 1))
    advanceTimeBy(4_000)
    assertTrue(s.session.captions.value.all { it.source == CaptionSource.Offline })
    advanceTimeBy(20_000)
    val sent = s.translator.calls.flatMap { it.second.sentences }
    assertEquals(listOf("Newer.", "Older."), sent)
    assertTrue(s.session.captions.value.all { it.source == CaptionSource.Online })
    assertNull(s.session.captions.value.first().offlineReason)
  }
}
