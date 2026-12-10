package io.github.minhhoang2608.devcaption.data.fake

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeModelAvailabilityTest {
  @Test
  fun markAndClearEmit() = runTest {
    val a = FakeModelAvailability()
    a.unavailable.test {
      assertEquals(emptySet<String>(), awaitItem())
      a.markUnavailable("x")
      assertEquals(setOf("x"), awaitItem())
      a.clear("x")
      assertEquals(emptySet<String>(), awaitItem())
      a.clear("unknown")
      expectNoEvents()
    }
  }
}
