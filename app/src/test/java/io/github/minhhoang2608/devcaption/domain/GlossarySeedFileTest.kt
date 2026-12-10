package io.github.minhhoang2608.devcaption.domain

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlossarySeedFileTest {
  private val file = File("src/main/assets/glossary-seed.json")

  private fun entries(): List<GlossaryEntry> {
    val text =
      Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(file.readBytes()))
        .toString()
    return GlossarySeed.parse(text)
  }

  @Test
  fun isValidUtf8WithAtLeast150Entries() {
    assertTrue(entries().size >= 150)
  }

  @Test
  fun hasNoDuplicateTerms() {
    val e = entries()
    assertEquals(e.size, e.map { it.term.trim().lowercase(Locale.ROOT) }.toSet().size)
    assertEquals(e.size, e.map { it.term.fold() }.toSet().size)
  }

  @Test
  fun hasNoBlankFieldsAndShortNotes() {
    for (e in entries()) {
      assertTrue(e.term, e.term.isNotBlank() && e.translation.isNotBlank())
      assertTrue(e.term, (e.note?.length ?: 0) <= 80)
    }
  }
}
