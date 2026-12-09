package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TranslateErrorTest {
  private val all: List<TranslateError> =
    listOf(
      TranslateError.RateLimited,
      TranslateError.NoCredit,
      TranslateError.InvalidKey,
      TranslateError.Timeout,
      TranslateError.EmptyResponse,
      TranslateError.OfflinePackMissing,
      TranslateError.NetworkUnavailable,
      TranslateError.ServerError(500),
      TranslateError.PlaceholderMismatch(PlaceholderError.DUPLICATED, 1),
    )

  /** Exhaustive: adding a subclass breaks compilation here until [all] is extended. */
  private fun ensureListed(e: TranslateError): Boolean =
    when (e) {
      TranslateError.RateLimited,
      TranslateError.NoCredit,
      TranslateError.InvalidKey,
      TranslateError.Timeout,
      TranslateError.EmptyResponse,
      TranslateError.OfflinePackMissing,
      TranslateError.NetworkUnavailable,
      is TranslateError.ServerError,
      is TranslateError.PlaceholderMismatch -> true
    }

  @Test
  fun allErrorsArePlainKotlinWithUniqueSnakeCaseCodes() {
    assertTrue(all.all(::ensureListed))
    assertEquals(all.size, all.map { it.code }.toSet().size)
    assertTrue(all.all { it.code.matches(Regex("[a-z]+(_[a-z]+)*")) })
  }

  @Test
  fun toStringNeverContainsKey() {
    val key = "sk-or-v1-TESTKEY1234567890"
    for (e in all) {
      for (text in listOf(e.toString(), e.message.orEmpty(), e.localizedMessage.orEmpty())) {
        assertFalse(text.contains(key))
        assertFalse(text.contains("sk-"))
      }
      assertNull(e.cause)
    }
  }

  @Test
  fun codesMatchGolden() {
    assertEquals("offline_model_missing", TranslateError.OfflinePackMissing.code)
    assertEquals("openrouter_key_missing", TranslateWarning.NoKey.code)
    assertEquals("openrouter_key_invalid", TranslateWarning.InvalidKey.code)
  }
}
