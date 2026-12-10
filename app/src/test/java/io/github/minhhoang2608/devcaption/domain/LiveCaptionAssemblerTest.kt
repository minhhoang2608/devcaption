package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine.Step
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveCaptionAssemblerTest {
  private class MapEngine(private val vi: String) : TranslateEngine {
    override suspend fun translate(text: String, direction: Direction) =
      TranslateResult(vi, TranslationSource.OPENROUTER)
  }

  private class GatedEngine : TranslateEngine {
    val gates = mutableMapOf<String, CompletableDeferred<String>>()

    override suspend fun translate(text: String, direction: Direction): TranslateResult {
      val g = gates.getOrPut(text) { CompletableDeferred() }
      return TranslateResult(g.await(), TranslationSource.OPENROUTER)
    }

    fun gate(text: String) = gates.getOrPut(text) { CompletableDeferred() }
  }

  private class RecordingEngine : TranslateEngine {
    val calls = mutableListOf<String>()

    override suspend fun translate(text: String, direction: Direction): TranslateResult {
      calls += text
      return TranslateResult("vi:$text", TranslationSource.OPENROUTER)
    }
  }

  @Test
  fun interim_updates_single_trailing_caption() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = LiveSession(flow, RecordingEngine(), backgroundScope)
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
  fun final_replaces_interim_then_fills_translation() = runTest {
    val vi = "Chúng ta có thể dời ngày release sang thứ Năm không?"
    val gated = GatedEngine()
    val en = "Can we move the release to Thursday?"
    val script =
      listOf(
        Step(100, SpeechEvent.Interim("Can we move the release")),
        Step(100, SpeechEvent.Final(en, 0)),
      )
    val s = LiveSession(FakeSpeechEngine(script).events(emptyFlow()), gated, backgroundScope)
    advanceTimeBy(250)
    runCurrent()
    val before = s.captions.value.single()
    assertEquals(en, before.english)
    assertNull(before.vietnamese)
    assertFalse(before.isInterim)
    gated.gate(en).complete(vi)
    runCurrent()
    val after = s.captions.value.single()
    assertEquals(vi, after.vietnamese)
    assertEquals(CaptionSource.Online, after.source)
    assertEquals(0, after.speakerIndex)
    assertFalse(after.isInterim)
  }

  @Test
  fun out_of_order_translations_keep_speech_order() = runTest {
    val gated = GatedEngine()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = LiveSession(flow, gated, backgroundScope)
    runCurrent()
    flow.emit(SpeechEvent.Final("first", 0))
    flow.emit(SpeechEvent.Final("second", 1))
    runCurrent()
    gated.gate("second").complete("hai")
    runCurrent()
    assertEquals(listOf("first", "second"), s.captions.value.map { it.english })
    assertNull(s.captions.value[0].vietnamese)
    assertEquals("hai", s.captions.value[1].vietnamese)
    gated.gate("first").complete("một")
    runCurrent()
    assertEquals(listOf("một", "hai"), s.captions.value.map { it.vietnamese })
  }

  @Test
  fun offline_source_maps_to_Offline() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val s =
      LiveSession(flow, FakeTranslateEngine(source = TranslationSource.MLKIT), backgroundScope)
    runCurrent()
    flow.emit(SpeechEvent.Final("Hello.", 0))
    runCurrent()
    assertEquals(CaptionSource.Offline, s.captions.value.single().source)
  }

  @Test
  fun engine_error_keeps_english() = runTest {
    val engine = FakeTranslateEngine().also { it.failWith(TranslateError.Timeout) }
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = LiveSession(flow, engine, backgroundScope)
    runCurrent()
    flow.emit(SpeechEvent.Final("Hello.", 0))
    runCurrent()
    val c = s.captions.value.single()
    assertEquals("Hello.", c.english)
    assertNull(c.vietnamese)
    assertNull(c.source)
    assertFalse(c.isInterim)
    engine.failWith(null)
    flow.emit(SpeechEvent.Final("Next.", 0))
    runCurrent()
    assertEquals("[VI] Next.", s.captions.value.last().vietnamese)
  }

  @Test
  fun interims_never_translated() = runTest {
    val engine = RecordingEngine()
    val flow = MutableSharedFlow<SpeechEvent>()
    val s = LiveSession(flow, engine, backgroundScope)
    runCurrent()
    flow.emit(SpeechEvent.Interim("Hel"))
    flow.emit(SpeechEvent.Final("Hello.", 0))
    flow.emit(SpeechEvent.Interim("How a"))
    runCurrent()
    assertEquals(listOf("Hello."), engine.calls)
    val list = s.captions.value
    assertEquals(listOf("Hello.", "How a"), list.map { it.english })
    assertTrue(list.last().isInterim)
  }

  @Test
  fun failed_event_does_not_change_list_and_cancel_stops_collection() = runTest {
    val flow = MutableSharedFlow<SpeechEvent>()
    val scope = kotlinx.coroutines.CoroutineScope(coroutineContext + kotlinx.coroutines.Job())
    val s = LiveSession(flow, RecordingEngine(), scope)
    runCurrent()
    flow.emit(SpeechEvent.Final("Hi.", 0))
    runCurrent()
    flow.emit(SpeechEvent.Failed("boom"))
    runCurrent()
    assertEquals(1, s.captions.value.size)
    scope.cancel()
    runCurrent()
    assertEquals(0, flow.subscriptionCount.value)
  }

  @Test
  fun new_session_restarts_speaker_numbering() = runTest {
    val labels = SpeakerLabels("Người %d")
    val flowA = MutableSharedFlow<SpeechEvent>()
    val scopeA = kotlinx.coroutines.CoroutineScope(coroutineContext + kotlinx.coroutines.Job())
    val a = LiveSession(flowA, RecordingEngine(), scopeA)
    runCurrent()
    flowA.emit(SpeechEvent.Final("From A.", 1))
    runCurrent()
    assertEquals("Người 2", labels.label(a.captions.value.single().speakerIndex))
    scopeA.cancel()
    runCurrent()

    val flowB = MutableSharedFlow<SpeechEvent>()
    val b = LiveSession(flowB, RecordingEngine(), backgroundScope)
    runCurrent()
    flowB.emit(SpeechEvent.Final("From B.", 0))
    runCurrent()
    val only = b.captions.value.single()
    assertEquals("From B.", only.english)
    assertEquals(0, only.speakerIndex)
    assertEquals("Người 1", labels.label(only.speakerIndex))
  }
}
