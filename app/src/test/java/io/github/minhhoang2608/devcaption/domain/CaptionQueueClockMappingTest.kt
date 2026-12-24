package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CaptionQueueClockMappingTest {
  private val wallStart = 1_700_000_000_000L
  private val monoStart = 5_000_000L

  @Test
  fun mapping_anchors_monotonic_time_to_the_wall_clock() {
    val map = wallClockOf(wallStart, monoStart)
    assertEquals(Instant.ofEpochMilli(wallStart), map(monoStart))
    assertEquals(Instant.ofEpochMilli(wallStart + 12_345), map(monoStart + 12_345))
  }

  /** A text translation takes a slot with a wall-clock instant, then live cards take theirs. */
  private fun fill(instantOf: (Long) -> Instant): Pair<SlidingWindowRateLimiter, CaptionQueue> {
    val limiter = SlidingWindowRateLimiter()
    assertTrue(limiter.tryAcquire(Instant.ofEpochMilli(wallStart)))
    val queue = CaptionQueue(limiter, instantWhileAbove = 4, instantOf = instantOf)
    // Live cards take their slots through the queue's own time mapping, as a flush does.
    repeat(17) { assertTrue(limiter.tryAcquire(instantOf(monoStart + (it + 1) * 100L))) }
    return limiter to queue
  }

  @Test
  fun without_the_mapping_a_wall_clock_entry_blocks_eviction_forever() {
    val (limiter, queue) = fill { Instant.ofEpochMilli(it) }
    // Far later than 60 s: the wall-clock entry at the front is never evicted by monotonic time
    // (it still counts as used, and it blocks the evicting of the entries behind it).
    val later = monoStart + 600_000
    assertEquals(17, queue.remaining(later))
    assertFalse(limiter.tryAcquire(Instant.ofEpochMilli(later)))
  }

  @Test
  fun with_the_mapping_live_and_text_calls_free_their_slots_together() {
    val (limiter, queue) = fill(wallClockOf(wallStart, monoStart))
    assertEquals(0, queue.remaining(monoStart + 2_000))
    // The text call's slot (wall start) frees first, then the live ones, 60 s after each.
    assertEquals(1, queue.remaining(monoStart + 60_000))
    assertEquals(monoStart + 60_000, queue.nextRefillAtMs(monoStart + 59_000))
    assertEquals(18, queue.remaining(monoStart + 62_000))
    // A text translation at the matching wall time sees the same free slots.
    assertTrue(limiter.tryAcquire(Instant.ofEpochMilli(wallStart + 62_000)))
    assertEquals(17, queue.remaining(monoStart + 62_000))
  }
}
