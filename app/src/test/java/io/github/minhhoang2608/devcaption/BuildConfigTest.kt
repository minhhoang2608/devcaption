package io.github.minhhoang2608.devcaption

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BuildConfigTest {
  @Test
  fun e2eFlagFollowsGradleProperty() {
    assertEquals(System.getProperty("e2e") == "true", BuildConfig.E2E)
  }
}
