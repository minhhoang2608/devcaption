package io.github.minhhoang2608.devcaption.domain

import java.text.Normalizer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MatchHighlighterTest {
  @Test
  fun foldedQueryMatchesOriginalText() {
    val text = "Quy trình triển khai"
    val r = highlightRanges(text, "trien khai")
    assertEquals(listOf(10..19), r)
    assertEquals("triển khai", text.substring(r[0]))
  }

  @Test
  fun uppercaseAndDStroke() {
    val text = "Đăng nhập"
    val r = highlightRanges(text, "dang")
    assertEquals("Đăng", text.substring(r[0]))
  }

  @Test
  fun decomposedTextKeepsMarksInside() {
    val text = Normalizer.normalize("Quy trình triển khai", Normalizer.Form.NFD)
    val r = highlightRanges(text, "trien khai")
    assertEquals(1, r.size)
    assertEquals(Normalizer.normalize("triển khai", Normalizer.Form.NFD), text.substring(r[0]))
  }

  @Test
  fun severalOccurrences() {
    val text = "Deploy, deploy, DEPLOY"
    assertEquals(listOf(0..5, 8..13, 16..21), highlightRanges(text, "deploy"))
  }

  @Test
  fun blankQueryGivesNothing() {
    assertTrue(highlightRanges("abc", "").isEmpty())
    assertTrue(highlightRanges("abc", "  ").isEmpty())
  }
}
