package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.maskKey
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InMemoryKeyStoreTest {
  private val key = "sk-or-v1-xyzabcd"

  @Test
  fun saveMaskReadDelete() = runTest {
    val s = InMemoryKeyStore()
    s.save(KeyService.OPENROUTER, key)
    assertTrue(s.hasKey(KeyService.OPENROUTER))
    assertEquals("sk-…abcd", s.masked(KeyService.OPENROUTER))
    assertEquals(key, s.read(KeyService.OPENROUTER))
    s.delete(KeyService.OPENROUTER)
    assertFalse(s.hasKey(KeyService.OPENROUTER))
    assertNull(s.read(KeyService.OPENROUTER))
  }

  @Test
  fun unknownService() = runTest {
    val s = InMemoryKeyStore()
    assertFalse(s.hasKey(KeyService.DEEPGRAM))
    assertNull(s.masked(KeyService.DEEPGRAM))
    assertNull(s.read(KeyService.DEEPGRAM))
  }

  @Test
  fun toStringHidesValues() = runTest {
    val s = InMemoryKeyStore(mapOf(KeyService.SONIOX to "dummy-soniox-value"))
    s.save(KeyService.OPENROUTER, key)
    assertFalse(s.toString().contains(key))
    assertFalse(s.toString().contains("dummy-soniox-value"))
    assertTrue(s.toString().contains("OPENROUTER"))
  }

  @Test
  fun maskShortAndBoundary() {
    assertEquals("…", maskKey("abc1234"))
    assertEquals("abc…5678", maskKey("abcd5678"))
    assertEquals("0123…".take(3) + "…cdef", maskKey("0123456789abcdef"))
  }

  @Test
  fun sonioxMaskedShortForm() = runTest {
    val s = InMemoryKeyStore()
    s.save(KeyService.SONIOX, "sk-soniox-xyzabcd")
    assertTrue(s.hasKey(KeyService.SONIOX))
    assertEquals("sk-…abcd", s.masked(KeyService.SONIOX))
    assertFalse(s.hasKey(KeyService.DEEPGRAM))
  }

  @Test
  fun toStringHidesSonioxKey() = runTest {
    val s = InMemoryKeyStore()
    s.save(KeyService.SONIOX, "sk-soniox-xyzabcd")
    assertFalse(s.toString().contains("xyzabcd"))
  }

  @Test
  fun cleansKeysOnSaveAndRead() =
    kotlinx.coroutines.runBlocking {
      val store = InMemoryKeyStore(mapOf(KeyService.SONIOX to "ab\u200Bcd"))
      store.save(KeyService.OPENROUTER, " sk-\u200Bx\n")
      org.junit.jupiter.api.Assertions.assertEquals("sk-x", store.read(KeyService.OPENROUTER))
      org.junit.jupiter.api.Assertions.assertEquals("abcd", store.read(KeyService.SONIOX))
    }
}
