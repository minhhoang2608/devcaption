package io.github.minhhoang2608.devcaption.data

import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RealKeyCheckerTest {
  private val keyStore = InMemoryKeyStore()
  private val seen = mutableListOf<String>()
  private val checker =
    RealKeyChecker(
      keyStore,
      mapOf(
        KeyService.OPENROUTER to
          ServiceKeyChecker {
            seen += "or:$it"
            KeyCheckResult.Valid
          },
        KeyService.DEEPGRAM to
          ServiceKeyChecker {
            seen += "dg:$it"
            KeyCheckResult.Invalid
          },
      ),
    )

  @Test
  fun noStoredKeyIsInvalidWithoutACall() = runTest {
    assertEquals(KeyCheckResult.Invalid, checker.check(KeyService.OPENROUTER))
    assertEquals(emptyList<String>(), seen)
  }

  @Test
  fun dispatchesByService() = runTest {
    keyStore.save(KeyService.OPENROUTER, "k1")
    keyStore.save(KeyService.DEEPGRAM, "k2")
    assertEquals(KeyCheckResult.Valid, checker.check(KeyService.OPENROUTER))
    assertEquals(KeyCheckResult.Invalid, checker.check(KeyService.DEEPGRAM))
    assertEquals(listOf("or:k1", "dg:k2"), seen)
  }

  @Test
  fun sonioxIsUnsupportedHere() = runTest {
    keyStore.save(KeyService.SONIOX, "k3")
    assertEquals(KeyCheckResult.Other("unsupported"), checker.check(KeyService.SONIOX))
  }
}
