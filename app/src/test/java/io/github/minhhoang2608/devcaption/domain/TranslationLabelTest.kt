package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TranslationLabelTest {
  private val src = "We will start from the basics."
  private val vi = "Chúng ta sẽ bắt đầu từ những kiến thức cơ bản."

  @Test
  fun ticketReplyIsCleaned() {
    assertEquals(vi, TranslationLabel.strip(src, "**Bản dịch:**\n\n$vi"))
  }

  @Test
  fun everyLabelAndShape() {
    for (name in listOf("Bản dịch", "Dịch", "Tiếng Việt", "Translation")) {
      for (label in listOf("$name:", "**$name:**", "**$name**:", "__${name}__:")) {
        assertEquals(vi, TranslationLabel.strip(src, "$label\n$vi"), label)
        assertEquals(vi, TranslationLabel.strip(src, "$label $vi"), label)
      }
    }
  }

  @Test
  fun labelInSourceIsKept() {
    assertEquals("Bản dịch: x", TranslationLabel.strip("Translation: x", "Bản dịch: x"))
    assertEquals("Bản dịch: x", TranslationLabel.strip("**Bản dịch:** y", "Bản dịch: x"))
  }

  @Test
  fun noColonOrMiddleIsUntouched() {
    val a = "Dịch vụ này chạy trên `k8s`"
    assertEquals(a, TranslationLabel.strip(src, a))
    val b = "Translation memory is useful"
    assertEquals(b, TranslationLabel.strip(src, b))
    val c = "Xin chào\nBản dịch: x"
    assertEquals(c, TranslationLabel.strip(src, c))
  }

  @Test
  fun markdownAfterLabelIsKept() {
    val body = "**đậm**\n```\ncode\n```\n- mục"
    assertEquals(body, TranslationLabel.strip(src, "Bản dịch:\n$body"))
  }

  @Test
  fun labelOnlyBecomesBlank() {
    assertEquals("", TranslationLabel.strip(src, "**Bản dịch:**"))
  }

  @Test
  fun partialHidesLabelAsItStreams() {
    assertEquals("", TranslationLabel.stripPartial(src, "**"))
    assertEquals("", TranslationLabel.stripPartial(src, "**Bản d"))
    assertEquals("", TranslationLabel.stripPartial(src, "Transl"))
    assertEquals("", TranslationLabel.stripPartial(src, "**Bản dịch:**"))
    assertEquals("Chúng", TranslationLabel.stripPartial(src, "**Bản dịch:**\n\nChúng"))
    assertEquals("Dữ liệu", TranslationLabel.stripPartial(src, "Dữ liệu"))
    assertEquals("Dịch vụ", TranslationLabel.stripPartial(src, "Dịch vụ"))
  }
}
