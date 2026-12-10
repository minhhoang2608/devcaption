package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveSessionBatchTest {
  /** Online for LLM batches, Offline for batches the queue sent to the offline engine. */
  private class EngineEchoTranslator : LiveTranslator {
    val llmFlushTimes = mutableListOf<Long>()

    override suspend fun translate(batch: CaptionBatch, context: LiveContext): LiveTranslation {
      val online = batch.engine == CaptionEngine.Llm
      if (online) llmFlushTimes += batch.flushAtMs
      return LiveTranslation(
        batch.sentences.map { LiveSentence(it, "vi:$it") },
        if (online) LiveSource.Online else LiveSource.Offline,
      )
    }
  }

  @Test
  fun rate_limit_sends_overflow_batches_offline_without_gaps() = runTest {
    val translator = EngineEchoTranslator()
    val flow = MutableSharedFlow<SpeechEvent>()
    val queue = CaptionQueue(SlidingWindowRateLimiter())
    val s = LiveSession(flow, translator, queue, backgroundScope) { currentTime }
    runCurrent()
    // One speaker change per sentence: one batch per final, 25 batches in 50 s.
    repeat(25) { i ->
      flow.emit(SpeechEvent.Final("Sentence $i.", i % 2))
      advanceTimeBy(2_000)
    }
    advanceTimeBy(4_000)
    runCurrent()
    val captions = s.captions.value
    assertEquals(25, captions.size)
    captions.forEach {
      assertNotNull(it.source)
      assertNotNull(it.vietnamese)
    }
    val times = translator.llmFlushTimes
    assertTrue(times.size in 1..18)
    assertTrue(captions.any { it.source == CaptionSource.Offline })
    times.forEach { t -> assertTrue(times.count { it >= t && it < t + 60_000 } <= 18) }
  }
}
