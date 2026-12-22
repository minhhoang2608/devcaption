package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class VisionModelsTest {
  @Test
  fun setMainSwapsWithBackup() {
    assertEquals("b" to "a", VisionModels.setMain("a", "b", "b"))
    assertEquals("c" to "b", VisionModels.setMain("a", "b", "c"))
    assertNull(VisionModels.setMain("a", "b", " "))
  }

  @Test
  fun setBackupRejectsMainAndClears() {
    assertEquals(VisionModels.Result(false, null), VisionModels.setBackup("a", "a"))
    assertEquals(VisionModels.Result(true, null), VisionModels.setBackup("a", null))
    assertEquals(VisionModels.Result(true, null), VisionModels.setBackup("a", ""))
    assertEquals(VisionModels.Result(true, "b"), VisionModels.setBackup("a", "b"))
  }
}
