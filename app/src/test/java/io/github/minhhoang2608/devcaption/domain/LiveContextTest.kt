package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LiveContextTest {
  @Test fun emptyByDefault() = assertEquals(emptyList<ContextPair>(), LiveContext().recent())

  @Test
  fun keepsOnlyLastThree() {
    val c = LiveContext()
    (1..5).forEach { c.add("e$it", "v$it") }
    assertEquals(listOf(3, 4, 5).map { ContextPair("e$it", "v$it") }, c.recent())
  }

  @Test
  fun recentWithFewerThanThree() {
    val c = LiveContext()
    c.add("a", "A")
    c.add("b", "B")
    assertEquals(listOf(ContextPair("a", "A"), ContextPair("b", "B")), c.recent())
  }

  @Test
  fun clearEmpties() {
    val c = LiveContext()
    c.add("a", "A")
    c.clear()
    assertEquals(emptyList<ContextPair>(), c.recent())
  }
}
