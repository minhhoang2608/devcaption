package io.github.minhhoang2608.devcaption.data

import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ServiceKeyChecker
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
        KeyService.SONIOX to
          ServiceKeyChecker {
            seen += "sx:$it"
            KeyCheckResult.Valid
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
  fun typedKeyIsCheckedWithoutBeingStored() = runTest {
    assertEquals(KeyCheckResult.Valid, checker.check(KeyService.OPENROUTER, "typed"))
    assertEquals(listOf("or:typed"), seen)
    assertFalse(keyStore.hasKey(KeyService.OPENROUTER))
  }

  @Test
  fun blankTypedKeyIsInvalidWithoutACall() = runTest {
    assertEquals(KeyCheckResult.Invalid, checker.check(KeyService.OPENROUTER, " "))
    assertEquals(emptyList<String>(), seen)
  }

  @Test
  fun sonioxDispatchesToItsChecker() = runTest {
    assertEquals(KeyCheckResult.Invalid, checker.check(KeyService.SONIOX))
    assertEquals(emptyList<String>(), seen)
    keyStore.save(KeyService.SONIOX, "k3")
    assertEquals(KeyCheckResult.Valid, checker.check(KeyService.SONIOX))
    assertEquals(listOf("sx:k3"), seen)
  }

  @Test
  fun typedKeyWithInvisibleCharactersReachesTheServiceCleaned() = runTest {
    assertEquals(
      KeyCheckResult.Valid,
      checker.check(KeyService.OPENROUTER, "sk-\u200Babc\uFEFF \n"),
    )
    assertEquals(listOf("or:sk-abc"), seen)
  }

  @Test
  fun invisibleOnlyTypedKeyIsInvalidWithoutACall() = runTest {
    assertEquals(KeyCheckResult.Invalid, checker.check(KeyService.DEEPGRAM, "\u200B\uFEFF\u00A0"))
    assertEquals(emptyList<String>(), seen)
  }
}
