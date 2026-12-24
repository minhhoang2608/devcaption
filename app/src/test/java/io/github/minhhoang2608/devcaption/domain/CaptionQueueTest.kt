package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.domain.CaptionQueueEvent.Final
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CaptionQueueTest {
  private fun queue(limit: Int = 18) =
    CaptionQueue(SlidingWindowRateLimiter(limit, Duration.ofSeconds(60)))

  @Test
  fun `three fast sentences flush by size`() {
    val q = queue()
    val out = listOf(0L, 400, 900).flatMap { q.onEvent(Final(it, 0, "s$it")) }
    assertEquals(1, out.size)
    assertEquals(CaptionFlushReason.Size, out[0].reason)
    assertEquals(900, out[0].flushAtMs)
    assertEquals(3, out[0].sentences.size)
    assertEquals(CaptionEngine.Llm, out[0].engine)
  }

  @Test
  fun `window is measured from the first sentence`() {
    val q = queue()
    val out =
      listOf(0L, 2500, 3100).flatMap { q.onEvent(Final(it, 0, "s$it")) } + q.advanceTo(10_000)
    assertEquals(listOf(3000L, 6100L), out.map { it.flushAtMs })
    assertEquals(listOf(listOf("s0", "s2500"), listOf("s3100")), out.map { it.sentences })
    assertTrue(out.all { it.reason == CaptionFlushReason.Window })
  }

  @Test
  fun `nineteenth batch in a minute goes offline and denied ones do not count`() {
    val q = queue()
    val out =
      (0 until 20).flatMap { q.onEvent(Final(it * 3_000L, 0, "s$it")) } + q.advanceTo(60_000)
    assertEquals(18, out.count { it.engine == CaptionEngine.Llm })
    assertEquals(CaptionEngine.Offline, out.last().engine)
    val later = q.onEvent(Final(130_000, 0, "x")) + q.advanceTo(140_000)
    assertEquals(CaptionEngine.Llm, later.single().engine)
  }

  @Test
  fun `speaker change flushes old batch at the new final`() {
    val q = queue()
    q.onEvent(Final(0, 1, "a"))
    val out = q.onEvent(Final(500, 2, "b"))
    assertEquals(CaptionFlushReason.Speaker, out.single().reason)
    assertEquals(500, out.single().flushAtMs)
    assertEquals(1, out.single().speaker)
    assertEquals(3500L, q.nextDeadlineMs())
  }

  @Test
  fun `utterance end and stop flush, interim does nothing, stop closes`() {
    val q = queue()
    assertTrue(q.onEvent(CaptionQueueEvent.Interim(0)).isEmpty())
    assertNull(q.nextDeadlineMs())
    q.onEvent(Final(100, 0, "a"))
    assertEquals(
      CaptionFlushReason.UtteranceEnd,
      q.onEvent(CaptionQueueEvent.UtteranceEnd(200)).single().reason,
    )
    q.onEvent(Final(300, 0, "b"))
    assertEquals(CaptionFlushReason.Stop, q.onEvent(CaptionQueueEvent.Stop(400)).single().reason)
    assertTrue(q.onEvent(Final(500, 0, "c")).isEmpty())
    assertTrue(q.advanceTo(99_999).isEmpty())
  }

  @Test
  fun `a stop that is not the last flushes and keeps the queue open`() {
    val q = queue()
    q.onEvent(Final(100, 0, "a"))
    val first = q.onEvent(CaptionQueueEvent.Stop(200, last = false)).single()
    assertEquals(CaptionFlushReason.Stop, first.reason)
    q.onEvent(Final(300, 0, "b"))
    assertEquals(listOf("b"), q.onEvent(CaptionQueueEvent.Stop(400)).single().sentences)
    assertTrue(q.onEvent(Final(500, 0, "c")).isEmpty())
  }

  @Test
  fun `stop on empty queue emits nothing`() {
    assertTrue(queue().onEvent(CaptionQueueEvent.Stop(0)).isEmpty())
  }

  @Test
  fun `flow adapter fires the window without new events`() = runTest {
    val seen = mutableListOf<Pair<Long, CaptionBatch>>()
    val events = flow {
      emit(Final(0, 0, "a"))
      kotlinx.coroutines.delay(10_000)
      emit(CaptionQueueEvent.Stop(10_000))
    }
    events.captionBatches(queue()) { currentTime }.toList().forEach { seen += 0L to it }
    assertEquals(1, seen.size)
    assertEquals(CaptionFlushReason.Window, seen[0].second.reason)
    assertEquals(3000, seen[0].second.flushAtMs)
  }

  private fun assertNull(v: Any?) = org.junit.jupiter.api.Assertions.assertNull(v)
}

class CaptionQueueBudgetTest {
  private val limiter = SlidingWindowRateLimiter()

  @org.junit.jupiter.api.Test
  fun instant_while_plenty_then_groups_below_the_reserve() {
    val q = CaptionQueue(limiter, instantWhileAbove = 4)
    // 18 slots: finals flush at once until 4 are left.
    var instant = 0
    for (i in 0 until 14) {
      instant += q.onEvent(CaptionQueueEvent.Final(i.toLong(), 0, "s$i")).size
    }
    org.junit.jupiter.api.Assertions.assertEquals(14, instant)
    org.junit.jupiter.api.Assertions.assertTrue(q.isLow(14))
    org.junit.jupiter.api.Assertions.assertTrue(
      q.onEvent(CaptionQueueEvent.Final(14, 0, "a")).isEmpty()
    )
    org.junit.jupiter.api.Assertions.assertTrue(
      q.onEvent(CaptionQueueEvent.Final(15, 0, "b")).isEmpty()
    )
    val out = q.advanceTo(3_014)
    org.junit.jupiter.api.Assertions.assertEquals(listOf("a", "b"), out.single().sentences)
  }

  @org.junit.jupiter.api.Test
  fun instantOf_is_used_for_the_limiter() {
    val q = CaptionQueue(limiter, instantOf = { java.time.Instant.ofEpochMilli(it + 1_000_000) })
    q.onEvent(CaptionQueueEvent.Final(0, 0, "x"))
    q.onEvent(CaptionQueueEvent.Stop(0))
    org.junit.jupiter.api.Assertions.assertEquals(
      17,
      limiter.remaining(java.time.Instant.ofEpochMilli(1_000_000)),
    )
    org.junit.jupiter.api.Assertions.assertEquals(17, q.remaining(0))
    org.junit.jupiter.api.Assertions.assertEquals(60_000L, q.nextRefillAtMs(0))
  }
}
