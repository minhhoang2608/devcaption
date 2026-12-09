package io.github.minhhoang2608.devcaption

import io.github.minhhoang2608.devcaption.data.RealEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import org.junit.jupiter.api.Assertions.assertInstanceOf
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

  @Test
  fun e2eExposesTranslationFakes() {
    val c = AppContainer(isE2E = true)
    assertInstanceOf(FakeTranslateEngine::class.java, c.translateEngine)
    assertInstanceOf(FakeUsageCounter::class.java, c.usageCounter)
  }
}
