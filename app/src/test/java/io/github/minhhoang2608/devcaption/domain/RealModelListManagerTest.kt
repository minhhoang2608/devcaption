package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RealModelListManagerTest {
  private val settings = FakeSettingsRepository(AppSettings(models = listOf("A", "B")))
  private val availability = FakeModelAvailability()

  private fun manager(ids: Set<String>?) =
    RealModelListManager(settings, FakeModelCatalog(allIds = ids), availability)

  private suspend fun models() = settings.settings.first().models

  @Test
  fun unknownIdIsNotFoundAndSettingsUnchanged() = runTest {
    assertEquals(AddResult.NotFound, manager(setOf("A", "B")).add("zzz"))
    assertEquals(listOf("A", "B"), models())
  }

  @Test
  fun knownPaidIdIsAppendedLast() = runTest {
    assertEquals(AddResult.Added, manager(setOf("A", "B", "paid/x")).add(" paid/x "))
    assertEquals(listOf("A", "B", "paid/x"), models())
  }

  @Test
  fun unreachableCatalogIsUnverified() = runTest {
    assertEquals(AddResult.Unverified, manager(null).add("C"))
    assertEquals(listOf("A", "B"), models())
  }

  @Test
  fun blankIsNotFound() = runTest {
    assertEquals(AddResult.NotFound, manager(setOf("A")).add("  "))
  }

  @Test
  fun addingUnavailableIdClearsIt() = runTest {
    availability.markUnavailable("C")
    manager(setOf("C")).add("C")
    assertEquals(emptySet<String>(), availability.unavailable.first())
  }

  @Test
  fun refreshMarksMissingAndClearsReturned() = runTest {
    manager(setOf("B")).refreshAvailability()
    assertEquals(setOf("A"), availability.unavailable.first())
    manager(setOf("A", "B")).refreshAvailability()
    assertEquals(emptySet<String>(), availability.unavailable.first())
  }

  @Test
  fun refreshWithNullListChangesNothing() = runTest {
    availability.markUnavailable("A")
    manager(null).refreshAvailability()
    assertEquals(setOf("A"), availability.unavailable.first())
  }
}
