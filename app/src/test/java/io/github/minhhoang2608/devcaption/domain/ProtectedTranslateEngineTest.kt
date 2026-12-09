package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ProtectedTranslateEngineTest {
  private class Recording(private val transform: (String) -> String) : TranslateEngine {
    val inputs = mutableListOf<String>()
    var lastDirection: Direction? = null
    val results = mutableListOf<TranslateResult>()

    override suspend fun translate(text: String, direction: Direction): TranslateResult {
      inputs += text
      lastDirection = direction
      return TranslateResult(transform(text), TranslationSource.MLKIT).also { results += it }
    }
  }

  @Test
  fun keepsInlineCodeWithFakeEngine() = runTest {
    val engine = ProtectedTranslateEngine(FakeTranslateEngine())
    val r = engine.translate("The pipeline fails when `npm ci` runs.", Direction.EN_VI)
    assertTrue("`npm ci`" in r.text)
    assertEquals(TranslationSource.OPENROUTER, r.source)
  }

  @Test
  fun missingPlaceholderThrows() = runTest {
    val inner = Recording { it.replace(Regex("⟦\\d+⟧"), "") }
    val e =
      assertThrows<PlaceholderMismatch> {
        ProtectedTranslateEngine(inner).translate("Run `npm ci` now.", Direction.EN_VI)
      }
    assertEquals(PlaceholderError.MISSING, e.error)
    assertEquals(1, inner.inputs.size)
    assertFalse("npm" in e.message.orEmpty())
  }

  @Test
  fun alteredPlaceholderThrows() = runTest {
    val spaced = Recording { it.replace("⟦0⟧", "⟦ 0 ⟧") }
    assertEquals(
      PlaceholderError.MISSING,
      assertThrows<PlaceholderMismatch> {
          ProtectedTranslateEngine(spaced).translate("Run `npm ci` now.", Direction.EN_VI)
        }
        .error,
    )
    val renumbered = Recording { it.replace("⟦0⟧", "⟦7⟧") }
    assertEquals(
      PlaceholderError.UNKNOWN,
      assertThrows<PlaceholderMismatch> {
          ProtectedTranslateEngine(renumbered).translate("Run `npm ci` now.", Direction.EN_VI)
        }
        .error,
    )
  }

  @Test
  fun duplicatedPlaceholderThrows() = runTest {
    val inner = Recording { it.replace("⟦0⟧", "⟦0⟧ ⟦0⟧") }
    val e =
      assertThrows<PlaceholderMismatch> {
        ProtectedTranslateEngine(inner).translate("Run `npm ci` now.", Direction.EN_VI)
      }
    assertEquals(PlaceholderError.DUPLICATED, e.error)
  }

  @Test
  fun multiSegmentRoundTripWithReorderingEngine() = runTest {
    val segments =
      listOf(
        "```kotlin\nval a = 1\n```",
        "https://example.com/a?b=1",
        "src/main/App.kt",
        "$ ./gradlew assembleDebug",
        "getUserById()",
      )
    val text =
      "Look at\n${segments[0]}\nSee ${segments[1]} and ${segments[2]} then\n" +
        "${segments[3]}\nCall ${segments[4]} now."
    val inner = Recording { it.split(" ").reversed().joinToString(" ") }
    val r = ProtectedTranslateEngine(inner).translate(text, Direction.EN_VI)
    segments.forEach { assertTrue(it in r.text, it) }
    segments.forEach { s -> assertFalse(inner.inputs.any { s in it }, s) }
  }

  @Test
  fun plainTextPassesThrough() = runTest {
    val inner = Recording { "Chúng ta cần triển khai API." }
    val text = "We need to deploy the API."
    val r = ProtectedTranslateEngine(inner).translate(text, Direction.EN_VI)
    assertEquals(listOf(text), inner.inputs)
    assertSame(inner.results.single(), r)
  }

  @Test
  fun directionAndSourceAreKept() = runTest {
    val inner = Recording { it }
    val r = ProtectedTranslateEngine(inner).translate("Chạy `npm ci` đi.", Direction.VI_EN)
    assertEquals(Direction.VI_EN, inner.lastDirection)
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals("Chạy `npm ci` đi.", r.text)
  }
}
