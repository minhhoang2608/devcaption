package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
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
  fun unmarking_affects_new_captions_only() = runTest {
    val r = Rig(this)
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Final("Old.", 0))
    runCurrent()
    r.dir.setMe(0, false)
    runCurrent()
    assertTrue(r.session.captions.value.isEmpty())
    r.flow.emit(SpeechEvent.Final("New.", 0))
    advanceTimeBy(10_000)
    runCurrent()
    val shown = r.session.captions.value.single()
    assertEquals("New.", shown.english)
    assertNotNull(shown.vietnamese)
    assertEquals(listOf("New."), r.translator.sentences)
    assertEquals(2, r.session.allCaptions.value.size)
  }

  @Test
  fun interim_lines_are_not_filtered() = runTest {
    val r = Rig(this)
    r.dir.setMe(0, true)
    runCurrent()
    r.flow.emit(SpeechEvent.Interim("Hel"))
    runCurrent()
    assertEquals(1, r.session.captions.value.size)
    assertTrue(r.session.captions.value.single().isInterim)
  }
}
