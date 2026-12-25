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

  @Test
  fun cards_that_grow_while_in_flight_stay_online_within_the_budget() = runTest {
    val s = setup()
    repeat(60) { i ->
      if (i % 3 == 0) {
        // A pause sends the card; its sentence ends while the request runs, so it is re-sent.
        s.flow.emit(SpeechEvent.Final("Part $i is spoken here", 0))
        s.flow.emit(SpeechEvent.UtteranceEnd)
        advanceTimeBy(300)
        s.flow.emit(SpeechEvent.Final("and it goes on.", 0))
        advanceTimeBy(4_700)
      } else {
        s.flow.emit(SpeechEvent.Final("Sentence number $i is spoken here.", 0))
        advanceTimeBy(5_000)
      }
    }
    advanceTimeBy(10_000)
    val captions = s.session.captions.value
    assertEquals(60, captions.size)
    assertTrue(captions.none { it.offlineReason == LiveWarning.PerMinuteLimit })
    assertTrue(captions.all { it.source == CaptionSource.Online })
    assertTrue(captions.filter { it.english.endsWith("it goes on.") }.all { it.vietnamese != null })
    // The re-sends really happened: more calls than cards.
    val times = s.translator.calls.map { it.first }
    assertTrue(times.size > 60)
    times.forEach { t -> assertTrue(times.count { it >= t && it < t + 60_000 } <= 18) }
  }

  @Test
  fun resend_of_a_changed_card_merges_into_the_next_call_when_budget_is_low() = runTest {
    val limiter = SlidingWindowRateLimiter()
    repeat(15) { limiter.tryAcquire(Instant.ofEpochMilli(0)) }
    val s = setup(limiter)
    s.flow.emit(SpeechEvent.Final("Alpha part", 0))
    s.flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    assertEquals(1, s.translator.calls.size)
    advanceTimeBy(300)
    // The card changes while its request runs: no second call yet.
    s.flow.emit(SpeechEvent.Final("continues.", 0))
    advanceTimeBy(300)
    assertEquals(1, s.translator.calls.size)
    // The first reply arrives; the draft of the old text stays while the re-send waits.
    advanceTimeBy(1_000)
    assertEquals(1, s.translator.calls.size)
    val shown = s.session.captions.value.single()
    assertEquals("Alpha part continues.", shown.english)
    assertEquals("vi:Alpha part", shown.vietnamese)
    advanceTimeBy(600)
    s.flow.emit(SpeechEvent.Final("Next one.", 0))
    advanceTimeBy(1_000)
    assertEquals(1, s.translator.calls.size)
    // The window ends: one call carries both the re-send and the next card.
    advanceTimeBy(3_000)
    assertEquals(2, s.translator.calls.size)
    assertEquals(
      listOf("Alpha part continues.", "Next one."),
      s.translator.calls[1].second.sentences,
    )
    advanceTimeBy(2_000)
    assertEquals("vi:Alpha part continues.", s.session.captions.value.first().vietnamese)
  }

  @Test
  fun retry_waits_until_more_than_the_reserve_of_slots_is_free() = runTest {
    val limiter = SlidingWindowRateLimiter()
    // One slot frees per second from 5 s on: k-th slot frees at 5 s + k s.
    repeat(18) { k -> limiter.tryAcquire(Instant.ofEpochMilli(-55_000L + k * 1_000L)) }
    val s = setup(limiter)
    advanceTimeBy(1_000)
    s.flow.emit(SpeechEvent.Final("Hello there.", 0))
    advanceTimeBy(3_500)
    assertEquals(CaptionSource.Offline, s.session.captions.value.single().source)
    // Slots are free from 5 s but at most 4 (the reserve) until 9 s: no retry call.
    advanceTimeBy(4_000)
    assertTrue(limiter.remaining(Instant.ofEpochMilli(currentTime)) in 1..4)
    assertTrue(s.translator.calls.isEmpty())
    advanceTimeBy(1_500)
    assertEquals(1, s.translator.calls.size)
    assertEquals(listOf("Hello there."), s.translator.calls[0].second.sentences)
  }

  @Test
  fun card_offline_by_limit_on_last_attempt_is_retried_online() = runTest {
    var llmCalls = 0
    val translator =
      object : LiveTranslator {
        override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
          if (batch.engine != CaptionEngine.Llm) return offline(batch)
          delay(100)
          return if (llmCalls++ == 0) offline(batch)
          else
            LiveTranslation(batch.sentences.map { LiveSentence(it, "vi:$it") }, LiveSource.Online)
        }

        private fun offline(batch: CaptionBatch) =
          LiveTranslation(
            batch.sentences.map { LiveSentence(it, "off:$it") },
            LiveSource.Offline,
            warning = LiveWarning.PerMinuteLimit,
          )
      }
    val flow = MutableSharedFlow<SpeechEvent>()
    val queue =
      CaptionQueue(
        SlidingWindowRateLimiter(),
        maxSentences = 3,
        instantWhileAbove = 4,
        instantOf = { Instant.ofEpochMilli(it) },
      )
    val session = LiveSession(flow, translator, queue, backgroundScope) { currentTime }
    runCurrent()
    flow.emit(SpeechEvent.Final("Hello there.", 0))
    advanceTimeBy(20_000)
    assertEquals(2, llmCalls)
    val card = session.captions.value.single()
    assertEquals(CaptionSource.Online, card.source)
    assertNull(card.offlineReason)
  }
}
