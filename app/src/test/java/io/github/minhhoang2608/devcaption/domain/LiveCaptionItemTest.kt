package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveCaptionItemTest {
  private fun cap(id: Long, speaker: Int, interim: Boolean = false) =
    Caption(id, speaker, "t$id", null, null, isInterim = interim)

  private fun items(all: List<Caption>, hiddenSpeakers: Set<Int>, conn: (Caption) -> Int = { 0 }) =
    captionItems(all, conn) { it.speakerIndex in hiddenSpeakers }

  @Test
  fun one_placeholder_per_consecutive_run() {
    val r = items(listOf(cap(1, 0), cap(2, 0), cap(3, 1), cap(4, 0)), setOf(0))
    assertEquals(
      listOf(
        LiveCaptionItem.Hidden(0, 0, 1),
        LiveCaptionItem.Card(cap(3, 1)),
        LiveCaptionItem.Hidden(0, 0, 4),
      ),
      r,
    )
  }

  @Test
  fun other_connection_starts_a_new_run() {
    val r = items(listOf(cap(1, 0), cap(2, 0)), setOf(0)) { if (it.id == 1L) 0 else 1 }
    assertEquals(listOf(LiveCaptionItem.Hidden(0, 0, 1), LiveCaptionItem.Hidden(0, 1, 2)), r)
  }

  @Test
  fun key_is_stable_while_the_run_grows() {
    val short = items(listOf(cap(1, 0)), setOf(0)).single().key
    val long = items(listOf(cap(1, 0), cap(2, 0), cap(3, 0)), setOf(0)).single().key
    assertEquals(short, long)
    assertEquals("c3", items(listOf(cap(3, 1)), setOf(0)).single().key)
  }

  @Test
  fun hidden_interim_yields_nothing() {
    assertTrue(items(listOf(cap(1, 0, interim = true)), setOf(0)).isEmpty())
  }
}
