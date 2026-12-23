package io.github.minhhoang2608.devcaption.ui.glossary

import io.github.minhhoang2608.devcaption.domain.GlossaryCsv
import java.io.IOException
import java.nio.charset.CharacterCodingException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class GlossaryFileIoTest {
  private val header = "term,translation,keep_english,note\r\n"

  @Test
  fun decode_windows1258Bytes_throwsCharacterCodingException() {
    // "Ki" + 0xEA (ê in Windows-1258) + "m tra": 0xEA starts a 3-byte sequence in UTF-8.
    val bytes =
      header.toByteArray(Charsets.US_ASCII) +
        byteArrayOf(0x74, 0x2C, 0x4B, 0x69, 0xEA.toByte(), 0x6D, 0x20, 0x74, 0x72, 0x61, 0x0D, 0x0A)
    val e = assertThrows<CharacterCodingException> { decodeUtf8Strict(bytes) }
    assertTrue(e is IOException)
  }

  @Test
  fun decode_truncatedMultibyte_throws() {
    val bytes = "ok".toByteArray() + byteArrayOf(0xE1.toByte(), 0xBB.toByte())
    assertThrows<CharacterCodingException> { decodeUtf8Strict(bytes) }
  }

  @Test
  fun decode_utf8WithoutBom_returnsTextUnchanged() {
    val text = header + "test,kiểm thử ă đ,false,\r\n"
    assertEquals(text, decodeUtf8Strict(text.toByteArray(Charsets.UTF_8)))
  }

  @Test
  fun decode_utf8WithBom_keepsBomForCsvToStrip() {
    val text = header + "test,kiểm thử,false,\r\n"
    val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    val decoded = decodeUtf8Strict(bom + text.toByteArray(Charsets.UTF_8))
    assertEquals('﻿', decoded[0])
    assertEquals(GlossaryCsv.parse(text), GlossaryCsv.parse(decoded))
  }
}
