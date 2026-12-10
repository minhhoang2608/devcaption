package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.CaptionBatch
import io.github.minhhoang2608.devcaption.domain.CaptionEngine
import io.github.minhhoang2608.devcaption.domain.CaptionFlushReason
import io.github.minhhoang2608.devcaption.domain.LiveContext
import io.github.minhhoang2608.devcaption.domain.LiveSentence
import io.github.minhhoang2608.devcaption.domain.LiveSource
import io.github.minhhoang2608.devcaption.domain.LiveTranslation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeLiveTranslatorTest {
  private fun batch(s: String) =
    CaptionBatch(0, CaptionFlushReason.Window, 0, listOf(s), CaptionEngine.Llm)

  @Test
  fun echoesByDefaultAndRecordsBatches() = runTest {
    val fake = FakeLiveTranslator()
    val ctx = LiveContext()
    val r = fake.translate(batch("hi"), ctx)
    assertEquals("vi:hi", r.sentences.single().vietnamese)
    assertEquals(1, fake.batches.size)
    assertEquals(1, ctx.recent().size)
  }

  @Test
  fun scriptedResultsComeFirst() = runTest {
    val fake = FakeLiveTranslator()
    fake.enqueue(LiveTranslation(listOf(LiveSentence("hi", null)), LiveSource.Offline))
    assertEquals(LiveSource.Offline, fake.translate(batch("hi"), LiveContext()).source)
    assertEquals(LiveSource.Online, fake.translate(batch("hi"), LiveContext()).source)
  }
}
