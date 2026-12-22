package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AppSettings
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeModelCatalogTest {
  @Test
  fun freeModels() = runTest {
    val m = FakeModelCatalog().freeModels()
    assertTrue(m.isNotEmpty())
    assertTrue(m.all { it.endsWith(":free") })
    assertTrue(AppSettings.DEFAULT_MODEL in m)
  }

  @Test
  fun allModelIds() = runTest {
    assertEquals(FakeModelCatalog().freeModels().toSet(), FakeModelCatalog().allModelIds())
    assertEquals(null, FakeModelCatalog(allIds = null).allModelIds())
  }

  @Test
  fun freeVisionModelsDefaultToTheTwoVisionDefaults() = runTest {
    assertEquals(
      listOf(AppSettings.DEFAULT_VISION_MODEL, AppSettings.DEFAULT_VISION_BACKUP_MODEL),
      FakeModelCatalog().freeVisionModels(),
    )
  }
}
