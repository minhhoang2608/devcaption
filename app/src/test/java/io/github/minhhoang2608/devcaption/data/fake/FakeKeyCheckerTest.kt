package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyService
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FakeKeyCheckerTest {
  private val results =
    listOf(
      KeyCheckResult.Valid,
      KeyCheckResult.Invalid,
      KeyCheckResult.NoNetwork,
      KeyCheckResult.Other("boom"),
    )

  @Test
  fun configuredResultForEveryService() = runTest {
    for (r in results) {
      val c = FakeKeyChecker().apply { result = r }
      for (s in KeyService.values()) assertEquals(r, c.check(s))
    }
  }

  @Test
  fun perServiceOverrideWins() = runTest {
    val c = FakeKeyChecker()
    c.perService[KeyService.DEEPGRAM] = KeyCheckResult.Invalid
    assertEquals(KeyCheckResult.Invalid, c.check(KeyService.DEEPGRAM))
    assertEquals(KeyCheckResult.Valid, c.check(KeyService.OPENROUTER))
    assertEquals(listOf(KeyService.DEEPGRAM, KeyService.OPENROUTER), c.checked)
  }

  @Test
  fun sonioxPerServiceResult() = runTest {
    val c = FakeKeyChecker()
    c.perService[KeyService.SONIOX] = KeyCheckResult.Invalid
    assertEquals(KeyCheckResult.Invalid, c.check(KeyService.SONIOX))
    assertEquals(KeyCheckResult.Valid, c.check(KeyService.DEEPGRAM))
  }
}
