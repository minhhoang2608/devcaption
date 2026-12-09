package io.github.minhhoang2608.devcaption

import io.github.minhhoang2608.devcaption.data.RealEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.GlossaryRepository
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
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

  @Test
  fun glossaryRepositoryIsStableInBothModes() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(isE2E = e2e)
      val repo: GlossaryRepository = c.glossaryRepository
      assertTrue(repo.javaClass.simpleName.isNotEmpty())
      assertSame(c.glossaryRepository, c.glossaryRepository)
    }
  }

  @Test
  fun historyRepositoryIsStableInBothModes() {
    for (e2e in listOf(true, false)) {
      val c = AppContainer(isE2E = e2e)
      assertInstanceOf(FakeHistoryRepository::class.java, c.historyRepository)
      assertSame(c.historyRepository, c.historyRepository)
    }
  }
}
