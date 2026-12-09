package io.github.minhhoang2608.devcaption

import io.github.minhhoang2608.devcaption.data.RealEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeEngines
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class AppContainerTest {
  @Test
  fun e2eUsesFakeEngines() {
    assertSame(FakeEngines, AppContainer(isE2E = true).engines)
  }

  @Test
  fun normalBuildUsesRealEngines() {
    assertSame(RealEngines, AppContainer(isE2E = false).engines)
  }
}
