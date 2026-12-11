package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine.Step
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    flow.emit(SpeechEvent.Final("first", 0))
    flow.emit(SpeechEvent.Final("second", 1))
    flow.emit(SpeechEvent.Final("third", 0))
    runCurrent()
    assertEquals(2, gated.batches.size)
    gated.gates[1].complete(Unit)
    runCurrent()
    assertEquals(listOf("first", "second", "third"), s.captions.value.map { it.english })
    assertNull(s.captions.value[0].vietnamese)
    assertEquals("vi:second", s.captions.value[1].vietnamese)
    gated.gates[0].complete(Unit)
    runCurrent()
    assertEquals("vi:first", s.captions.value[0].vietnamese)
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
}
