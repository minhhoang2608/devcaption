package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ThinkingModelsTest {
  private val list = listOf("lfm", "nemotron", "gemma")

  @Test
  fun aModelThatKeepsThinkingGoesBehindTheOthers() {
    val t = ThinkingModels()
    assertEquals("lfm", t.pick(list, emptySet()))
    t.report("lfm", 381)
    assertEquals("nemotron", t.pick(list, emptySet()))
  }

  @Test
  fun fewOrUnreportedReasoningTokensChangeNothing() {
    val t = ThinkingModels()
    t.pick(list, emptySet())
    t.report("lfm", ThinkingModels.REASONING_LIMIT - 1)
    t.report("lfm", null)
    t.report("lfm", 0)
    assertEquals("lfm", t.pick(list, emptySet()))
    t.report("lfm", ThinkingModels.REASONING_LIMIT)
    assertEquals("nemotron", t.pick(list, emptySet()))
  }

  @Test
  fun goneModelsAreSkippedAndWhenAllLeftKeepThinkingTheFirstAvailableIsUsed() {
    val t = ThinkingModels()
    t.pick(list, emptySet())
    t.report("lfm", 500)
    t.report("nemotron", 500)
    assertEquals("gemma", t.pick(list, emptySet()))
    assertEquals("nemotron", t.pick(list, setOf("gemma")))
    assertNull(t.pick(list, list.toSet()))
  }

  @Test
  fun aChangedModelListStartsOver() {
    val t = ThinkingModels()
    t.pick(list, emptySet())
    t.report("lfm", 500)
    assertEquals("nemotron", t.pick(list, emptySet()))
    val reordered = listOf("lfm", "gemma", "nemotron")
    assertEquals("lfm", t.pick(reordered, emptySet()))
  }

  @Test
  fun aGoneModelComingBackDoesNotClearTheThinkingOnes() {
    val t = ThinkingModels()
    t.pick(list, setOf("gemma"))
    t.report("lfm", 500)
    assertEquals("nemotron", t.pick(list, emptySet()))
  }
}
