package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PerMinuteLimitSettingTest {
  @Test
  fun readsTheCurrentValueAtCallTimeWithoutRecreatingTheRepository() = runTest {
    val repo = FakeSettingsRepository()
    assertTrue(repo.perMinuteLimitOn())
    repo.setPerMinuteLimit(false)
    assertFalse(repo.perMinuteLimitOn())
    repo.setPerMinuteLimit(true)
    assertTrue(repo.perMinuteLimitOn())
  }
}
