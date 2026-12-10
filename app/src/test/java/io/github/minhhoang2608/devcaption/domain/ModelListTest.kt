package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ModelListTest {
  @Test
  fun addAppendsAndIgnoresDuplicatesAndBlanks() {
    assertEquals(listOf("a", "b"), ModelList.add(listOf("a"), "b"))
    assertEquals(listOf("a"), ModelList.add(listOf("a"), "a"))
    assertEquals(listOf("a"), ModelList.add(listOf("a"), "  "))
  }

  @Test
  fun removeKeepsAtLeastOne() {
    assertEquals(listOf("b"), ModelList.remove(listOf("a", "b"), "a"))
    assertNull(ModelList.remove(listOf("a"), "a"))
    assertNull(ModelList.remove(listOf("a", "b"), "z"))
  }

  @Test
  fun moveSwapsAndRejectsOutOfRange() {
    assertEquals(listOf("b", "a", "c"), ModelList.move(listOf("a", "b", "c"), "b", true))
    assertEquals(listOf("a", "c", "b"), ModelList.move(listOf("a", "b", "c"), "b", false))
    assertNull(ModelList.move(listOf("a", "b"), "a", true))
    assertNull(ModelList.move(listOf("a", "b"), "b", false))
    assertNull(ModelList.move(listOf("a", "b"), "z", true))
  }
}
