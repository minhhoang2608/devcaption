package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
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
class LiveSessionSpeakerFilterTest {
  private class CountingTranslator : LiveTranslator {
    val sentences = mutableListOf<String>()

    override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
      sentences += batch.sentences
      return LiveTranslation(batch.sentences.map { LiveSentence(it, "vi:$it") }, LiveSource.Online)
    }
  }

  private class Rig(scope: TestScope) {
    val flow = MutableSharedFlow<SpeechEvent>()
    val translator = CountingTranslator()
    val dir = InMemorySpeakerDirectory(SpeakerLabels("Người %d"))
    val session =
      LiveSession(
        flow,
        translator,
        CaptionQueue(FakeRateLimiter()),
        scope.backgroundScope,
        dir,
        nowMs = { scope.testScheduler.currentTime },
      )
  }

  @Test
  fun marking_speaker_hides_existing_and_later_captions_others_stay() = runTest {
    val r = Rig(this)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("Hello.", 0))
    r.flow.emit(SpeechEvent.Final("Hi there.", 1))
    runCurrent()
    r.dir.setMe(1, true)
    runCurrent()
    assertEquals(listOf(0), r.session.captions.value.map { it.speakerIndex })
    r.flow.emit(SpeechEvent.Final("Again.", 1))
    advanceTimeBy(10_000)
    runCurrent()
    assertEquals(listOf(0), r.session.captions.value.map { it.speakerIndex })
    assertEquals(listOf(0, 1, 1), r.session.allCaptions.value.map { it.speakerIndex })
  }

  @Test
  fun final_from_me_speaker_is_stored_but_never_translated() = runTest {
    val r = Rig(this)
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("I will check.", 0))
    advanceTimeBy(10_000)
    runCurrent()
    assertTrue(r.translator.sentences.isEmpty())
    val saved = r.session.allCaptions.value.single()
    assertEquals("I will check.", saved.english)
    assertNull(saved.vietnamese)
    assertNull(saved.source)
    assertTrue(r.session.captions.value.isEmpty())
  }

  @Test
  fun unmark_restores_hidden_cards_in_original_order() = runTest {
    val r = Rig(this)
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("Mine.", 0))
    r.flow.emit(SpeechEvent.Final("Theirs.", 1))
    advanceTimeBy(10_000)
    runCurrent()
    assertEquals(listOf("Theirs."), r.session.captions.value.map { it.english })
    r.dir.setMe(0, false)
    advanceTimeBy(10_000)
    runCurrent()
    assertEquals(listOf("Mine.", "Theirs."), r.session.captions.value.map { it.english })
    assertEquals(2, r.session.allCaptions.value.size)
  }

  @Test
  fun unmark_translates_untranslated_cards_english_shows_until_reply() = runTest {
    val gate = CompletableDeferred<Unit>()
    val translator =
      object : LiveTranslator {
        override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
          gate.await()
          return LiveTranslation(
            batch.sentences.map { LiveSentence(it, "vi:$it") },
            LiveSource.Online,
          )
        }
      }
    val dir = InMemorySpeakerDirectory(SpeakerLabels("Người %d"))
    val flow = MutableSharedFlow<SpeechEvent>()
    val session =
      LiveSession(
        flow,
        translator,
        CaptionQueue(FakeRateLimiter()),
        backgroundScope,
        dir,
        nowMs = { testScheduler.currentTime },
      )
    dir.setMe(0, true)
    runCurrent()
    flow.emit(SpeechEvent.Final("Mine.", 0))
    advanceTimeBy(10_000)
    runCurrent()
    dir.setMe(0, false)
    runCurrent()
    val shown = session.captions.value.single()
    assertEquals("Mine.", shown.english)
    assertNull(shown.vietnamese)
    gate.complete(Unit)
    advanceTimeBy(10_000)
    runCurrent()
    assertEquals("vi:Mine.", session.captions.value.single().vietnamese)
  }

  @Test
  fun new_connection_forgets_marks_even_when_indexes_repeat() = runTest {
    val r = Rig(this)
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("Old me.", 0))
    runCurrent()
    r.flow.emit(SpeechEvent.NewConnection)
    runCurrent()
    assertFalse(r.dir.isMe(0))
    r.flow.emit(SpeechEvent.Final("Someone else.", 0))
    advanceTimeBy(10_000)
    runCurrent()
    assertEquals(listOf("Someone else."), r.session.captions.value.map { it.english })
    assertEquals(listOf(true, false), r.session.items.value.map { it is LiveCaptionItem.Hidden })
    assertEquals(2, r.session.allCaptions.value.size)
  }

  @Test
  fun old_placeholder_can_be_unmarked_after_new_connection() = runTest {
    val r = Rig(this)
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("Old me.", 0))
    runCurrent()
    r.flow.emit(SpeechEvent.NewConnection)
    runCurrent()
    val hidden = r.session.items.value.single() as LiveCaptionItem.Hidden
    assertEquals(0, hidden.connection)
    r.session.showHidden(hidden.connection, hidden.speakerIndex)
    advanceTimeBy(10_000)
    runCurrent()
    assertEquals(listOf("Old me."), r.session.captions.value.map { it.english })
    assertEquals(listOf("Old me."), r.translator.sentences)
  }

  @Test
  fun interim_of_marked_speaker_is_hidden() = runTest {
    val r = Rig(this)
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Interim("Hel", 0))
    runCurrent()
    assertTrue(r.session.captions.value.isEmpty())
    assertTrue(r.session.items.value.isEmpty())
    r.flow.emit(SpeechEvent.Interim("Hello", 1))
    runCurrent()
    assertEquals(1, r.session.captions.value.size)
  }

  @Test
  fun marked_lines_stay_in_allCaptions_after_mark_unmark_and_reconnect() = runTest {
    val r = Rig(this)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("One.", 0))
    runCurrent()
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("Two.", 0))
    runCurrent()
    r.flow.emit(SpeechEvent.NewConnection)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("Three.", 0))
    advanceTimeBy(10_000)
    runCurrent()
    r.dir.setMe(0, true)
    runCurrent()
    r.dir.setMe(0, false)
    runCurrent()
    assertEquals(
      listOf("One.", "Two.", "Three."),
      r.session.allCaptions.value.filter { !it.isInterim }.map { it.english },
    )
  }

  private fun TestScope.sessionOver(
    engine: FakeSpeechEngine
  ): Pair<LiveSession, InMemorySpeakerDirectory> {
    val dir = InMemorySpeakerDirectory(SpeakerLabels("Người %d"))
    val session =
      LiveSession(
        engine.events(emptyFlow()),
        CountingTranslator(),
        CaptionQueue(FakeRateLimiter()),
        backgroundScope,
        dir,
        nowMs = { testScheduler.currentTime },
      )
    return session to dir
  }

  private val script = listOf(FakeSpeechEngine.Step(500, SpeechEvent.Final("Hello there.", 0)))

  @Test
  fun markAfterScriptEnd_hidesRow_whenHeldOpen() = runTest {
    val (session, dir) = sessionOver(FakeSpeechEngine(script, holdOpen = true))
    advanceTimeBy(60_000)
    runCurrent()
    assertEquals(1, session.captions.value.size)
    dir.setMe(0, true)
    runCurrent()
    assertTrue(session.captions.value.isEmpty())
    assertEquals(listOf(true), session.items.value.map { it is LiveCaptionItem.Hidden })
  }

  @Test
  fun markAfterScriptEnd_finiteScript_hidesRow() = runTest {
    val (session, dir) = sessionOver(FakeSpeechEngine(script))
    advanceTimeBy(60_000)
    runCurrent()
    dir.setMe(0, true)
    runCurrent()
    assertTrue(session.captions.value.isEmpty())
    assertEquals(listOf(true), session.items.value.map { it is LiveCaptionItem.Hidden })
  }

  @Test
  fun unmarkAfterScriptEnd_restoresRowInOriginalPlace() = runTest {
    val script2 =
      listOf(
        FakeSpeechEngine.Step(500, SpeechEvent.Final("Mine.", 0)),
        FakeSpeechEngine.Step(500, SpeechEvent.Final("Theirs.", 1)),
      )
    val (session, dir) = sessionOver(FakeSpeechEngine(script2))
    advanceTimeBy(60_000)
    runCurrent()
    dir.setMe(0, true)
    runCurrent()
    assertEquals(listOf("Theirs."), session.captions.value.map { it.english })
    dir.setMe(0, false)
    runCurrent()
    assertEquals(listOf("Mine.", "Theirs."), session.captions.value.map { it.english })
    assertTrue(session.items.value.none { it is LiveCaptionItem.Hidden })
  }

  private class EndedRig(scope: TestScope, val gate: CompletableDeferred<Unit>) {
    val events = Channel<SpeechEvent>(Channel.UNLIMITED)
    val dir = InMemorySpeakerDirectory(SpeakerLabels("Người %d"))
    val translator =
      object : LiveTranslator {
        override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
          gate.await()
          return LiveTranslation(
            batch.sentences.map { LiveSentence(it, "vi:$it") },
            LiveSource.Online,
          )
        }
      }
    val session =
      LiveSession(
        events.receiveAsFlow(),
        translator,
        CaptionQueue(FakeRateLimiter()),
        scope.backgroundScope,
        dir,
        nowMs = { scope.testScheduler.currentTime },
      )
  }

  @Test
  fun unmarkAfterScriptEnd_translatesUntranslatedWhileQueueOpen() = runTest {
    val rig = EndedRig(this, CompletableDeferred())
    rig.dir.setMe(0, true)
    runCurrent()
    rig.events.send(SpeechEvent.Final("Mine.", 0))
    rig.events.send(SpeechEvent.Final("Theirs.", 1))
    advanceTimeBy(10_000)
    runCurrent() // "Theirs." is in flight behind the gate
    rig.events.close() // the speech flow ends while a translation is still running
    runCurrent()
    rig.dir.setMe(0, false)
    runCurrent()
    assertEquals(listOf("Mine.", "Theirs."), rig.session.captions.value.map { it.english })
    assertNull(rig.session.captions.value.first().vietnamese)
    rig.gate.complete(Unit)
    advanceTimeBy(10_000)
    runCurrent()
    assertEquals(listOf("vi:Mine.", "vi:Theirs."), rig.session.captions.value.map { it.vietnamese })
  }

  @Test
  fun unmarkAfterScriptEnd_closedQueue_staysEnglish() = runTest {
    val gate = CompletableDeferred<Unit>().apply { complete(Unit) }
    val rig = EndedRig(this, gate)
    rig.dir.setMe(0, true)
    runCurrent()
    rig.events.send(SpeechEvent.Final("Mine.", 0))
    rig.events.close()
    advanceTimeBy(10_000)
    runCurrent() // nothing in flight: the queue is closed
    rig.dir.setMe(0, false)
    advanceTimeBy(10_000)
    runCurrent()
    val shown = rig.session.captions.value.single()
    assertEquals("Mine.", shown.english)
    assertNull(shown.vietnamese)
  }

  @Test
  fun markAfterStop_isIgnored() = runTest {
    val (session, dir) = sessionOver(FakeSpeechEngine(script))
    advanceTimeBy(60_000)
    runCurrent()
    session.stop()
    runCurrent()
    dir.setMe(0, true)
    runCurrent()
    assertEquals(1, session.captions.value.size)
  }
}
