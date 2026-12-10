package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.AddResult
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
}
