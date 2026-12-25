package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PerMinuteLimitPolicyTest {
  @Test
  fun switchOnEveryModelTakesASlot() {
    assertTrue(takesSlot("vendor/free-model:free", true))
    assertTrue(takesSlot("vendor/paid-model", true))
  }

  @Test
  fun switchOffOnlyFreeModelsTakeASlot() {
    assertTrue(takesSlot("vendor/free-model:free", false))
    assertFalse(takesSlot("vendor/paid-model", false))
  }
}
