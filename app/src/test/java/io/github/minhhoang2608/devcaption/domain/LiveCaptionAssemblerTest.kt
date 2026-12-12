package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine.Step
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveCaptionAssemblerTest {
  private class GatedTranslator : LiveTranslator {
    val batches = mutableListOf<CaptionBatch>()
    val gates = mutableListOf<CompletableDeferred<Unit>>()

    override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
      batches += batch
      val g = CompletableDeferred<Unit>()
      gates += g
      g.await()
      return LiveTranslation(batch.sentences.map { LiveSentence(it, "vi:$it") }, LiveSource.Online)
    }
  }

  private fun TestScope.session(
    events: kotlinx.coroutines.flow.Flow<SpeechEvent>,
    translator: LiveTranslator,
  ) =
    LiveSession(events, translator, CaptionQueue(FakeRateLimiter()), backgroundScope) {
      currentTime
    }

  /** One request per card, as the app runs it. */
  private fun TestScope.perCard(
    events: kotlinx.coroutines.flow.Flow<SpeechEvent>,
    translator: LiveTranslator,
    speakers: SpeakerDirectory = NoSpeakerDirectory,
  ) =
    LiveSession(
      events,
      translator,
      CaptionQueue(FakeRateLimiter(), maxSentences = 1),
      backgroundScope,
      speakers,
      nowMs = { currentTime },
    )

  @Test
  fun interim_updates_single_trailing_caption() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, FakeLiveTranslator())
    runCurrent()
    flow.emit(SpeechEvent.Interim("Can we move the release"))
    runCurrent()
    val id = s.captions.value.single().id
    flow.emit(SpeechEvent.Interim("Can we move the release to"))
    runCurrent()
    val c = s.captions.value.single()
    assertTrue(c.isInterim)
    assertEquals("Can we move the release to", c.english)
    assertEquals(id, c.id)
  }

  @Test
  fun final_shows_english_at_once_then_fills_translation_after_window() = runTest {
    val en = "Can we move the release to Thursday?"
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Interim("Can we move the release"))
    flow.emit(SpeechEvent.Final(en, 0))
    advanceTimeBy(2_900)
    val before = s.captions.value.single()
    assertEquals(en, before.english)
    assertNull(before.vietnamese)
    assertFalse(before.isInterim)
    advanceTimeBy(200)
    runCurrent()
    val after = s.captions.value.single()
    assertEquals("vi:$en", after.vietnamese)
    assertEquals(CaptionSource.Online, after.source)
    assertEquals(1, translator.batches.size)
    assertEquals(CaptionFlushReason.Window, translator.batches.single().reason)
  }

  @Test
  fun end_of_events_flushes_pending_batch() = runTest {
    val translator = FakeLiveTranslator()
    val script = listOf(Step(100, SpeechEvent.Final("Bye.", 0)))
    val s = session(FakeSpeechEngine(script).events(emptyFlow()), translator)
    advanceTimeBy(200)
    runCurrent()
    assertEquals(CaptionFlushReason.Stop, translator.batches.single().reason)
    assertEquals("vi:Bye.", s.captions.value.single().vietnamese)
  }

  @Test
  fun three_finals_make_one_batch() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    listOf("a.", "b.", "c.").forEach {
      flow.emit(SpeechEvent.Final(it, 0))
      runCurrent()
    }
    assertEquals(1, translator.batches.size)
    assertEquals(CaptionFlushReason.Size, translator.batches.single().reason)
    assertEquals(listOf("vi:a.", "vi:b.", "vi:c."), s.captions.value.map { it.vietnamese })
  }

  @Test
  fun speaker_change_splits_batches() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("one.", 0))
    flow.emit(SpeechEvent.Final("two.", 1))
    runCurrent()
    assertEquals(CaptionFlushReason.Speaker, translator.batches.single().reason)
    assertEquals("vi:one.", s.captions.value[0].vietnamese)
    assertNull(s.captions.value[1].vietnamese)
  }

  @Test
  fun out_of_order_batches_keep_speech_order() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, gated)
    runCurrent()
    flow.emit(SpeechEvent.Final("first.", 0))
    flow.emit(SpeechEvent.Final("second.", 1))
    flow.emit(SpeechEvent.Final("third.", 0))
    runCurrent()
    assertEquals(2, gated.batches.size)
    gated.gates[1].complete(Unit)
    runCurrent()
    assertEquals(listOf("first.", "second.", "third."), s.captions.value.map { it.english })
    assertNull(s.captions.value[0].vietnamese)
    assertEquals("vi:second.", s.captions.value[1].vietnamese)
    gated.gates[0].complete(Unit)
    runCurrent()
    assertEquals("vi:first.", s.captions.value[0].vietnamese)
  }

  @Test
  fun offline_batch_marks_captions_offline_even_without_text() = runTest {
    val translator = FakeLiveTranslator()
    translator.enqueue(LiveTranslation(listOf(LiveSentence("Hello.", null)), LiveSource.Offline))
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("Hello.", 0))
    advanceTimeBy(3_000)
    runCurrent()
    val c = s.captions.value.single()
    assertEquals(CaptionSource.Offline, c.source)
    assertNull(c.vietnamese)
  }

  @Test
  fun stop_flushes_pending_batch() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("Bye.", 0))
    runCurrent()
    assertTrue(translator.batches.isEmpty())
    s.stop()
    s.join()
    assertEquals(CaptionFlushReason.Stop, translator.batches.single().reason)
    assertEquals("vi:Bye.", s.captions.value.single().vietnamese)
  }

  @Test
  fun interims_never_translated_and_failed_ignored() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Interim("Hel"))
    flow.emit(SpeechEvent.Final("Hello.", 0))
    flow.emit(SpeechEvent.Failed("boom"))
    flow.emit(SpeechEvent.Interim("How a"))
    advanceTimeBy(3_000)
    runCurrent()
    assertEquals(listOf(listOf("Hello.")), translator.batches.map { it.sentences })
    val list = s.captions.value
    assertEquals(listOf("Hello.", "How a"), list.map { it.english })
    assertTrue(list.last().isInterim)
  }

  @Test
  fun interim_carries_speaker_only_when_engine_knows_it() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, FakeLiveTranslator())
    runCurrent()
    flow.emit(SpeechEvent.Interim("I can"))
    runCurrent()
    assertFalse(s.captions.value.single().speakerKnown)
    flow.emit(SpeechEvent.Interim("I can pick", 1))
    runCurrent()
    val interim = s.captions.value.single()
    assertTrue(interim.isInterim)
    assertTrue(interim.speakerKnown)
    assertEquals(1, interim.speakerIndex)
    flow.emit(SpeechEvent.Final("I can pick that up.", 1))
    runCurrent()
    assertTrue(s.captions.value.single().speakerKnown)
  }

  @Test
  fun speaker_numbering_restarts_in_new_session() = runTest {
    val labels = SpeakerLabels("Người %d")
    val flowA = MutableSharedFlow<SpeechEvent>()
    val a = session(flowA, FakeLiveTranslator())
    runCurrent()
    flowA.emit(SpeechEvent.Final("From A.", 1))
    runCurrent()
    assertEquals("Người 2", labels.label(a.captions.value.single().speakerIndex))
    a.stop()
    val flowB = MutableSharedFlow<SpeechEvent>()
    val b = session(flowB, FakeLiveTranslator())
    runCurrent()
    flowB.emit(SpeechEvent.Final("From B.", 0))
    runCurrent()
    assertEquals("Người 1", labels.label(b.captions.value.single().speakerIndex))
  }

  @Test
  fun finals_cut_mid_sentence_are_joined_into_one_caption() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("Intelligent collaborator that amplifies across all of your", 0))
    runCurrent()
    val open = s.captions.value.single()
    assertTrue(open.isInterim)
    flow.emit(SpeechEvent.Interim("work. Claude", 0))
    runCurrent()
    assertEquals(
      "Intelligent collaborator that amplifies across all of your work. Claude",
      s.captions.value.single().english,
    )
    flow.emit(SpeechEvent.Final("work. Claude brings AI intelligence, but you bring", 0))
    runCurrent()
    val list = s.captions.value
    assertEquals(
      listOf(
        "Intelligent collaborator that amplifies across all of your work.",
        "Claude brings AI intelligence, but you bring",
      ),
      list.map { it.english },
    )
    assertEquals(listOf(false, true), list.map { it.isInterim })
    flow.emit(SpeechEvent.Final("the context and expertise.", 0))
    advanceTimeBy(3_000)
    runCurrent()
    assertEquals(
      listOf(
        listOf(
          "Intelligent collaborator that amplifies across all of your work.",
          "Claude brings AI intelligence, but you bring the context and expertise.",
        )
      ),
      translator.batches.map { it.sentences },
    )
    assertEquals(2, s.captions.value.size)
    assertTrue(s.captions.value.none { it.isInterim || it.vietnamese == null })
  }

  @Test
  fun speaker_change_closes_open_sentence() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("So we could", 0))
    flow.emit(SpeechEvent.Final("Yes, sure.", 1))
    runCurrent()
    assertEquals(listOf("So we could", "Yes, sure."), s.captions.value.map { it.english })
    assertEquals(listOf(0, 1), s.captions.value.map { it.speakerIndex })
    assertEquals(listOf(listOf("So we could")), translator.batches.map { it.sentences })
    assertEquals(CaptionFlushReason.Speaker, translator.batches.single().reason)
  }

  @Test
  fun open_sentence_is_closed_after_four_seconds() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("and then we ship it", 0))
    advanceTimeBy(3_900)
    runCurrent()
    assertTrue(s.captions.value.single().isInterim)
    advanceTimeBy(200)
    runCurrent()
    val c = s.captions.value.single()
    assertFalse(c.isInterim)
    assertEquals("and then we ship it", c.english)
    advanceTimeBy(3_000)
    runCurrent()
    assertEquals("vi:and then we ship it", s.captions.value.single().vietnamese)
  }

  @Test
  fun stop_translates_open_sentence_and_trailing_interim() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("No matter what you hope to accomplish,", 0))
    flow.emit(SpeechEvent.Interim("Claude offers support", 0))
    runCurrent()
    s.stop()
    s.join()
    val c = s.captions.value.single()
    assertFalse(c.isInterim)
    assertEquals("No matter what you hope to accomplish, Claude offers support", c.english)
    assertEquals("vi:${c.english}", c.vietnamese)
    assertEquals(CaptionFlushReason.Stop, translator.batches.single().reason)
  }

  @Test
  fun utterance_end_closes_open_sentence_and_flushes_batch_at_once() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("Let's ship it on Friday.", 0))
    flow.emit(SpeechEvent.Final("If QA agrees", 0))
    advanceTimeBy(1_000)
    runCurrent()
    assertTrue(translator.batches.isEmpty())
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    val batch = translator.batches.single()
    assertEquals(CaptionFlushReason.UtteranceEnd, batch.reason)
    assertEquals(1_000L, batch.flushAtMs)
    assertEquals(listOf("Let's ship it on Friday.", "If QA agrees"), batch.sentences)
    assertEquals(
      listOf("vi:Let's ship it on Friday.", "vi:If QA agrees"),
      s.captions.value.map { it.vietnamese },
    )
    assertTrue(s.captions.value.none { it.isInterim })
  }

  @Test
  fun utterance_end_with_nothing_pending_does_nothing() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.UtteranceEnd)
    flow.emit(SpeechEvent.Interim("So", 0))
    runCurrent()
    assertTrue(translator.batches.isEmpty())
    assertTrue(s.captions.value.single().isInterim)
  }

  @Test
  fun stop_ignores_blank_trailing_interim() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = session(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("We can merge it", 0))
    flow.emit(SpeechEvent.Interim("  ", 0))
    runCurrent()
    s.stop()
    s.join()
    assertEquals(listOf(listOf("We can merge it")), translator.batches.map { it.sentences })
    assertEquals("vi:We can merge it", s.captions.value.single().vietnamese)
  }

  @Test
  fun each_card_is_translated_as_soon_as_its_sentence_ends() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("Let's ship it.", 0))
    runCurrent()
    assertEquals("vi:Let's ship it.", s.captions.value.single().vietnamese)
    flow.emit(SpeechEvent.Final("QA agrees.", 0))
    runCurrent()
    assertEquals(
      listOf("vi:Let's ship it.", "vi:QA agrees."),
      s.captions.value.map { it.vietnamese },
    )
    assertEquals(listOf(0L, 0L), translator.batches.map { it.flushAtMs })
    assertTrue(translator.batches.all { it.sentences.size == 1 })
  }

  @Test
  fun words_after_a_pause_join_the_card_and_it_is_translated_again() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("Three,", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    assertEquals("vi:Three,", s.captions.value.single().vietnamese)
    flow.emit(SpeechEvent.Final("specifying rules.", 0))
    runCurrent()
    val card = s.captions.value.single()
    assertEquals("Three, specifying rules.", card.english)
    assertEquals("vi:Three, specifying rules.", card.vietnamese)
    assertEquals(
      listOf(listOf("Three,"), listOf("Three, specifying rules.")),
      translator.batches.map { it.sentences },
    )
  }

  @Test
  fun a_card_keeps_growing_and_is_resent_four_seconds_after_it_changed() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("What action do you want", 0))
    advanceTimeBy(4_001)
    runCurrent()
    assertEquals("vi:What action do you want", s.captions.value.single().vietnamese)
    flow.emit(SpeechEvent.Final("Claude to take", 0))
    advanceTimeBy(3_900)
    runCurrent()
    assertEquals(1, s.captions.value.size)
    assertEquals("What action do you want Claude to take", s.captions.value.single().english)
    assertEquals("vi:What action do you want", s.captions.value.single().vietnamese)
    advanceTimeBy(200)
    runCurrent()
    assertEquals("vi:What action do you want Claude to take", s.captions.value.single().vietnamese)
  }

  @Test
  fun a_card_that_grows_three_times_during_one_slow_reply_makes_two_requests() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, gated)
    runCurrent()
    flow.emit(SpeechEvent.Final("Three,", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    // The card grows at a pause, at another pause and when its sentence ends (it closes).
    flow.emit(SpeechEvent.Final("specifying", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    flow.emit(SpeechEvent.Final("the rules", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    flow.emit(SpeechEvent.Final("for it.", 0))
    runCurrent()
    assertEquals(1, gated.batches.size)
    gated.gates[0].complete(Unit)
    runCurrent()
    assertEquals("vi:Three,", s.captions.value.single().vietnamese)
    assertEquals(
      listOf(listOf("Three,"), listOf("Three, specifying the rules for it.")),
      gated.batches.map { it.sentences },
    )
    gated.gates[1].complete(Unit)
    runCurrent()
    assertEquals("vi:Three, specifying the rules for it.", s.captions.value.single().vietnamese)
    assertEquals(2, gated.batches.size)
  }

  @Test
  fun a_failed_request_still_sends_the_newest_text_of_its_card() = runTest {
    val translator =
      object : LiveTranslator {
        val batches = mutableListOf<CaptionBatch>()
        val gate = CompletableDeferred<Unit>()

        override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
          batches += batch
          if (batches.size == 1) {
            gate.await()
            error("network")
          }
          return LiveTranslation(
            batch.sentences.map { LiveSentence(it, "vi:$it") },
            LiveSource.Online,
          )
        }
      }
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("we can", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    flow.emit(SpeechEvent.Final("ship it.", 0))
    runCurrent()
    assertEquals(1, translator.batches.size)
    translator.gate.complete(Unit)
    runCurrent()
    assertEquals("vi:we can ship it.", s.captions.value.single().vietnamese)
  }

  @Test
  fun two_different_cards_still_translate_at_the_same_time() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, gated)
    runCurrent()
    flow.emit(SpeechEvent.Final("Let's ship it.", 0))
    flow.emit(SpeechEvent.Final("QA agrees.", 1))
    runCurrent()
    assertEquals(2, gated.batches.size)
    gated.gates[1].complete(Unit)
    runCurrent()
    assertEquals(listOf(null, "vi:QA agrees."), s.captions.value.map { it.vietnamese })
    gated.gates[0].complete(Unit)
    runCurrent()
    assertEquals(
      listOf("vi:Let's ship it.", "vi:QA agrees."),
      s.captions.value.map { it.vietnamese },
    )
  }

  @Test
  fun a_card_that_changes_while_its_request_runs_at_stop_is_still_translated() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, gated)
    runCurrent()
    flow.emit(SpeechEvent.Final("we can", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    flow.emit(SpeechEvent.Interim("ship it", 0))
    runCurrent()
    s.stop()
    runCurrent()
    assertEquals(1, gated.batches.size)
    gated.gates[0].complete(Unit)
    runCurrent()
    assertEquals(listOf("we can", "we can ship it"), gated.batches.map { it.sentences.single() })
    gated.gates[1].complete(Unit)
    s.join()
    assertEquals("vi:we can ship it", s.captions.value.single().vietnamese)
  }

  @Test
  fun sentence_end_or_speaker_change_starts_a_new_card() = runTest {
    val translator = FakeLiveTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, translator)
    runCurrent()
    flow.emit(SpeechEvent.Final("Done.", 0))
    flow.emit(SpeechEvent.Final("Next one", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    flow.emit(SpeechEvent.Final("Sure", 1))
    flow.emit(SpeechEvent.UtteranceEnd)
    flow.emit(SpeechEvent.Final("thing.", 0))
    runCurrent()
    assertEquals(listOf("Done.", "Next one", "Sure", "thing."), s.captions.value.map { it.english })
    assertEquals(listOf(0, 0, 1, 0), s.captions.value.map { it.speakerIndex })
    assertTrue(s.captions.value.none { it.vietnamese == null })
  }

  @Test
  fun me_cards_keep_growing_hidden_and_are_never_translated() = runTest {
    val translator = FakeLiveTranslator()
    val dir = InMemorySpeakerDirectory(SpeakerLabels("Người %d"))
    dir.setMe(0, true)
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = perCard(flow, translator, dir)
    runCurrent()
    flow.emit(SpeechEvent.Final("I will", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    flow.emit(SpeechEvent.Final("check it.", 0))
    runCurrent()
    assertTrue(translator.batches.isEmpty())
    assertTrue(s.captions.value.isEmpty())
    assertEquals(listOf("I will check it."), s.allCaptions.value.map { it.english })
  }

  private class SlowTranslator(private val ms: Long) : LiveTranslator {
    override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
      delay(ms)
      val sentences = batch.sentences.map { LiveSentence(it, "vi:$it") }
      return LiveTranslation(sentences, LiveSource.Online, model = "m:free")
    }
  }

  private fun TestScope.timed(
    events: kotlinx.coroutines.flow.Flow<SpeechEvent>,
    entries: MutableList<LatencyEntry>,
  ) =
    LiveSession(
      events,
      SlowTranslator(1_500),
      CaptionQueue(FakeRateLimiter(), maxSentences = 1),
      backgroundScope,
      latencyLog = { entries += it },
      nowMs = { currentTime },
    )

  @Test
  fun aFilledReplyIsTimedAndLogged() = runTest {
    val entries = mutableListOf<LatencyEntry>()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = timed(flow, entries)
    runCurrent()
    flow.emit(SpeechEvent.Final("Ship it.", 0))
    runCurrent()
    advanceTimeBy(1_501)
    val c = s.captions.value.single()
    assertEquals("vi:Ship it.", c.vietnamese)
    assertEquals(1_500L, c.latencyMs)
    val e = entries.single()
    assertEquals(c.id, e.cardId)
    assertEquals(1, e.send)
    assertEquals(1_500L, e.waitMs)
    assertEquals(1_500L, e.firstMs)
    assertEquals(CaptionSource.Online, e.source)
    assertEquals("m:free", e.model)
    assertNull(e.reason)
    assertEquals(0, e.inflight)
    assertEquals(1, e.sendsLastMin)
  }

  @Test
  fun aSecondSendOfACardHasItsOwnWaitAndNoFirstTime() = runTest {
    val entries = mutableListOf<LatencyEntry>()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = timed(flow, entries)
    runCurrent()
    flow.emit(SpeechEvent.Final("we can ship", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    advanceTimeBy(200)
    flow.emit(SpeechEvent.Final("on Thursday.", 0))
    runCurrent()
    advanceTimeBy(1_301)
    // The first reply is ready; the newest text waited for it and is sent now.
    assertEquals(listOf(1), entries.map { it.send })
    assertEquals(0, entries[0].inflight)
    advanceTimeBy(1_500)
    val second = entries.last()
    assertEquals(2, second.send)
    assertEquals(1_500L, second.waitMs)
    assertNull(second.firstMs)
    assertEquals(2, second.sendsLastMin)
    assertEquals(1_500L, s.captions.value.single().latencyMs)
    assertEquals("vi:we can ship on Thursday.", s.captions.value.single().vietnamese)
  }

  /** Each call streams its steps (wait, text so far) and then answers with its last text. */
  private class StreamingTranslator(private val calls: MutableList<List<Pair<Long, String>>>) :
    LiveTranslator {
    override suspend fun translate(batch: CaptionBatch, context: LiveContext) =
      translate(batch, context) {}

    override suspend fun translate(
      batch: CaptionBatch,
      context: LiveContext,
      onPartial: (List<String?>) -> Unit,
    ): LiveTranslation {
      val steps = calls.removeAt(0)
      for ((wait, text) in steps) {
        delay(wait)
        onPartial(listOf(text))
      }
      val sentences = listOf(LiveSentence(batch.sentences.single(), steps.last().second))
      return LiveTranslation(sentences, LiveSource.Online, model = "m:free")
    }
  }

  private fun TestScope.streaming(
    events: kotlinx.coroutines.flow.Flow<SpeechEvent>,
    translator: LiveTranslator,
    entries: MutableList<LatencyEntry>,
  ) =
    LiveSession(
      events,
      translator,
      CaptionQueue(FakeRateLimiter(), maxSentences = 1),
      backgroundScope,
      latencyLog = { entries += it },
      nowMs = { currentTime },
    )

  @Test
  fun aStreamedReplyFillsTheCardInStepsAndLogsTheFirstText() = runTest {
    val steps =
      listOf(300L to "Chúng ta", 300L to "Chúng ta có thể", 400L to "Chúng ta có thể ship.")
    val entries = mutableListOf<LatencyEntry>()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = streaming(flow, StreamingTranslator(mutableListOf(steps)), entries)
    runCurrent()
    flow.emit(SpeechEvent.Final("We can ship.", 0))
    runCurrent()
    advanceTimeBy(301)
    assertEquals("Chúng ta", s.captions.value.single().vietnamese)
    assertNull(s.captions.value.single().source)
    advanceTimeBy(300)
    assertEquals("Chúng ta có thể", s.captions.value.single().vietnamese)
    advanceTimeBy(400)
    val c = s.captions.value.single()
    assertEquals("Chúng ta có thể ship.", c.vietnamese)
    assertEquals(CaptionSource.Online, c.source)
    val e = entries.single()
    assertEquals(300L, e.firstTextMs)
    assertEquals(1_000L, e.waitMs)
  }

  @Test
  fun aStreamingResendNeverShrinksTheTranslationAlreadyShown() = runTest {
    val calls =
      mutableListOf(
        listOf(0L to "Ba,"),
        listOf(100L to "B", 100L to "Ba, chỉ định", 100L to "Ba, chỉ định quy tắc."),
      )
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = streaming(flow, StreamingTranslator(calls), mutableListOf())
    runCurrent()
    flow.emit(SpeechEvent.Final("Three,", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    assertEquals("Ba,", s.captions.value.single().vietnamese)
    flow.emit(SpeechEvent.Final("specifying rules.", 0))
    runCurrent()
    advanceTimeBy(101)
    assertEquals("Ba,", s.captions.value.single().vietnamese)
    advanceTimeBy(100)
    assertEquals("Ba, chỉ định", s.captions.value.single().vietnamese)
    advanceTimeBy(100)
    assertEquals("Ba, chỉ định quy tắc.", s.captions.value.single().vietnamese)
  }

  /** Answers each draft after its delay with "nháp:" and the text, or no draft when [fails]. */
  private class DelayedDrafts(private val delays: List<Long>, private val fails: Boolean = false) :
    DraftTranslator {
    val asked = mutableListOf<String>()

    override suspend fun draft(english: String): String? {
      asked += english
      delay(delays.getOrElse(asked.size - 1) { delays.last() })
      return if (fails) null else "nháp:$english"
    }
  }

  private fun TestScope.withDrafts(
    events: kotlinx.coroutines.flow.Flow<SpeechEvent>,
    translator: LiveTranslator,
    drafts: DraftTranslator,
  ) =
    LiveSession(
      events,
      translator,
      CaptionQueue(FakeRateLimiter(), maxSentences = 1),
      backgroundScope,
      drafts = drafts,
      nowMs = { currentTime },
    )

  @Test
  fun aSentCardShowsTheDraftUntilTheTranslationArrives() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = withDrafts(flow, gated, DelayedDrafts(listOf(50)))
    runCurrent()
    flow.emit(SpeechEvent.Final("Let's ship it.", 0))
    runCurrent()
    assertNull(s.captions.value.single().vietnamese)
    advanceTimeBy(51)
    val draft = s.captions.value.single()
    assertEquals("nháp:Let's ship it.", draft.vietnamese)
    assertTrue(draft.draft)
    gated.gates[0].complete(Unit)
    runCurrent()
    val done = s.captions.value.single()
    assertEquals("vi:Let's ship it.", done.vietnamese)
    assertFalse(done.draft)
  }

  @Test
  fun aLateDraftNeverReplacesTheTranslation() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = withDrafts(flow, gated, DelayedDrafts(listOf(1_000)))
    runCurrent()
    flow.emit(SpeechEvent.Final("Let's ship it.", 0))
    runCurrent()
    gated.gates[0].complete(Unit)
    runCurrent()
    advanceTimeBy(1_001)
    val c = s.captions.value.single()
    assertEquals("vi:Let's ship it.", c.vietnamese)
    assertFalse(c.draft)
  }

  @Test
  fun aDraftOfAGrownCardNeverReplacesTheTranslationOfItsShorterText() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    // The open card may also be drafted as the interim line before it is sent.
    val drafts = DelayedDrafts(listOf(500, 500, 10))
    val s = withDrafts(flow, gated, drafts)
    runCurrent()
    flow.emit(SpeechEvent.Final("we can", 0))
    flow.emit(SpeechEvent.UtteranceEnd)
    runCurrent()
    flow.emit(SpeechEvent.Final("ship it.", 0))
    advanceTimeBy(100)
    gated.gates[0].complete(Unit)
    runCurrent()
    advanceTimeBy(1_000)
    assertEquals(listOf("we can", "we can ship it."), drafts.asked.distinct())
    val c = s.captions.value.single()
    assertEquals("vi:we can", c.vietnamese)
    assertFalse(c.draft)
    gated.gates[1].complete(Unit)
    runCurrent()
    assertEquals("vi:we can ship it.", s.captions.value.single().vietnamese)
  }

  @Test
  fun aStreamedReplyReplacesTheDraftOnlyOnceItIsAsLong() = runTest {
    val calls = mutableListOf(listOf(100L to "Triển", 100L to "Triển khai đã thất bại rồi."))
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = withDrafts(flow, StreamingTranslator(calls), DelayedDrafts(listOf(10)))
    runCurrent()
    flow.emit(SpeechEvent.Final("Deploy failed.", 0))
    advanceTimeBy(150)
    assertEquals("nháp:Deploy failed.", s.captions.value.single().vietnamese)
    assertTrue(s.captions.value.single().draft)
    advanceTimeBy(100)
    val c = s.captions.value.single()
    assertEquals("Triển khai đã thất bại rồi.", c.vietnamese)
    assertFalse(c.draft)
  }

  @Test
  fun noDraftWhenTheOnDeviceEngineFails() = runTest {
    val gated = GatedTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = withDrafts(flow, gated, DelayedDrafts(listOf(10), fails = true))
    runCurrent()
    flow.emit(SpeechEvent.Final("Let's ship it.", 0))
    advanceTimeBy(100)
    assertNull(s.captions.value.single().vietnamese)
    gated.gates[0].complete(Unit)
    runCurrent()
    assertEquals("vi:Let's ship it.", s.captions.value.single().vietnamese)
  }

  @Test
  fun theInterimLineShowsADraftOfItsWords() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = withDrafts(flow, GatedTranslator(), DelayedDrafts(listOf(50)))
    runCurrent()
    flow.emit(SpeechEvent.Interim("we need to", 0))
    runCurrent()
    assertNull(s.captions.value.single().vietnamese)
    advanceTimeBy(51)
    val line = s.captions.value.single()
    assertTrue(line.isInterim)
    assertEquals("we need to", line.english)
    assertEquals("nháp:we need to", line.vietnamese)
    assertTrue(line.draft)
  }

  @Test
  fun fastInterimTextIsDraftedOneAtATimeAndTheNewestWordsLast() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val drafts = DelayedDrafts(listOf(50))
    val s = withDrafts(flow, GatedTranslator(), drafts)
    runCurrent()
    flow.emit(SpeechEvent.Interim("a", 0))
    advanceTimeBy(100)
    flow.emit(SpeechEvent.Interim("a b", 0))
    advanceTimeBy(100)
    flow.emit(SpeechEvent.Interim("a b c", 0))
    advanceTimeBy(50)
    flow.emit(SpeechEvent.Interim("a b c d", 0))
    // While "a" waits out the gap the line changes three times; only its newest text is asked.
    advanceTimeBy(1_000)
    assertEquals(listOf("a", "a b c d"), drafts.asked)
    assertEquals("nháp:a b c d", s.captions.value.single().vietnamese)
  }

  @Test
  fun aDraftOfAnInterimLineThatBecameACardIsDropped() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val drafts = DelayedDrafts(listOf(200))
    val s = withDrafts(flow, GatedTranslator(), drafts)
    runCurrent()
    flow.emit(SpeechEvent.Interim("we need", 0))
    advanceTimeBy(100)
    flow.emit(SpeechEvent.Final("We need it.", 0))
    advanceTimeBy(150)
    // The interim draft came back at 200 ms, after its line had gone: no line, no draft.
    val card = s.captions.value.single()
    assertFalse(card.isInterim)
    assertNull(card.vietnamese)
    advanceTimeBy(100)
    assertEquals("nháp:We need it.", s.captions.value.single().vietnamese)
  }

  @Test
  fun theInterimDraftStaysOnTheCardUntilTheCardsOwnDraftArrives() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = withDrafts(flow, GatedTranslator(), DelayedDrafts(listOf(10, 500)))
    runCurrent()
    flow.emit(SpeechEvent.Interim("we can ship it", 0))
    advanceTimeBy(20)
    flow.emit(SpeechEvent.Final("We can ship it.", 0))
    runCurrent()
    val card = s.captions.value.single()
    assertFalse(card.isInterim)
    assertEquals("nháp:we can ship it", card.vietnamese)
    assertTrue(card.draft)
    advanceTimeBy(501)
    assertEquals("nháp:We can ship it.", s.captions.value.single().vietnamese)
  }

  @Test
  fun noInterimDraftWhenTheOnDeviceEngineFails() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = withDrafts(flow, GatedTranslator(), DelayedDrafts(listOf(10), fails = true))
    runCurrent()
    flow.emit(SpeechEvent.Interim("we need to", 0))
    advanceTimeBy(100)
    val line = s.captions.value.single()
    assertNull(line.vietnamese)
    assertFalse(line.draft)
  }
}
