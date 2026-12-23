package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AddResult
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeModelListManagerTest {
  private fun fake(known: Set<String>?) =
    FakeModelListManager(FakeSettingsRepository(), FakeModelAvailability(), known)

  @Test
  fun addedNotFoundUnverified() = runTest {
    assertEquals(AddResult.Added, fake(setOf("x/y")).add("x/y"))
    assertEquals(AddResult.NotFound, fake(setOf("x/y")).add("q"))
    assertEquals(AddResult.Unverified, fake(null).add("x/y"))
  }

  @Test
  fun removedVisionBackup_canBeAddedAgain() = runTest {
    val manager = FakeModelListManager(FakeSettingsRepository(), FakeModelAvailability())
    val backup = AppSettings.DEFAULT_VISION_BACKUP_MODEL
    manager.remove(backup, ModelListKind.VISION)
    assertEquals(AddResult.Added, manager.add(backup, ModelListKind.VISION))
  }
}
