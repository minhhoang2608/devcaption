package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.domain.GlossaryCsv.Reason
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GlossaryCsvTest {
  private val tricky =
    listOf(
      GlossaryEntry(term = "a, b", translation = "say \"hi\"", keepEnglish = true, note = "n,1"),
      GlossaryEntry(term = "multi", translation = "l1\nl2\r\nl3", note = null),
      GlossaryEntry(term = "triển khai", translation = " yêu cầu hợp nhất ", note = "ghi chú"),
    )

  @Test
  fun exportStartsWithExactHeader() {
    assertTrue(GlossaryCsv.export(tricky).startsWith("term,translation,keep_english,note\r\n"))
    assertEquals("term,translation,keep_english,note\r\n", GlossaryCsv.export(emptyList()))
    val bytes = GlossaryCsv.exportBytes(tricky)
    assertEquals(GlossaryCsv.export(tricky), bytes.toString(Charsets.UTF_8))
    assertEquals('t'.code.toByte(), bytes[0])
  }

  @Test
  fun roundTripKeepsTrickyFieldsByteForByte() {
    val out = GlossaryCsv.export(tricky)
    val parsed = GlossaryCsv.parse(out)
    assertTrue(parsed.errors.isEmpty())
    assertEquals(tricky, parsed.entries)
    assertEquals(out, GlossaryCsv.export(parsed.entries))
  }

  @Test
  fun parseToleratesBomAndCrlfAndLf() {
    val body = "term,translation,keep_english,note"
    val a = GlossaryCsv.parse("﻿$body\r\nx,y,true,z\r\n")
    val b = GlossaryCsv.parse("$body\nx,y,true,z")
    assertEquals(a.entries, b.entries)
    assertEquals(1, a.entries.size)
  }

  @Test
  fun quotedFieldsAreDecoded() {
    val r = GlossaryCsv.parse("term,translation,keep_english,note\n\"a \"\"b\"\", c\",t,false,\n")
    assertEquals("a \"b\", c", r.entries.single().term)
  }

  @Test
  fun missingTermIsSkippedWithLineNumber() {
    val r =
      GlossaryCsv.parse("term,translation,keep_english,note\nok,t,true,\n ,t,true,\nok2,t,false,")
    assertEquals(listOf(GlossaryCsv.CsvRowError(3, Reason.MISSING_TERM)), r.errors)
    assertEquals(2, r.entries.size)
  }

  @Test
  fun badKeepEnglishIsSkippedWithLineNumber() {
    val r = GlossaryCsv.parse("term,translation,keep_english,note\na,t,yes,\nb,t,,\nc,t,TRUE,")
    assertEquals(
      listOf(
        GlossaryCsv.CsvRowError(2, Reason.BAD_KEEP_ENGLISH),
        GlossaryCsv.CsvRowError(3, Reason.BAD_KEEP_ENGLISH),
      ),
      r.errors,
    )
    assertEquals(listOf("c"), r.entries.map { it.term })
  }

  @Test
  fun wrongColumnCountAndUnterminatedQuoteReported() {
    val r = GlossaryCsv.parse("term,translation,keep_english,note\na,b\nc,d,true,\n\"e,f,true,")
    assertEquals(
      listOf(
        GlossaryCsv.CsvRowError(2, Reason.WRONG_COLUMN_COUNT),
        GlossaryCsv.CsvRowError(4, Reason.UNTERMINATED_QUOTE),
      ),
      r.errors,
    )
    assertEquals(1, r.entries.size)
  }

  @Test
  fun lineNumberCountsMultilineQuotedFields() {
    val r = GlossaryCsv.parse("term,translation,keep_english,note\na,\"x\ny\nz\",true,\n,t,true,")
    assertEquals(listOf(GlossaryCsv.CsvRowError(5, Reason.MISSING_TERM)), r.errors)
    assertEquals("x\ny\nz", r.entries.single().translation)
  }

  @Test
  fun badHeaderReturnsSingleError() {
    val r = GlossaryCsv.parse("foo,bar\na,b,true,")
    assertTrue(r.entries.isEmpty())
    assertEquals(listOf(GlossaryCsv.CsvRowError(1, Reason.BAD_HEADER)), r.errors)
    assertEquals(1, GlossaryCsv.parse("").errors.size)
  }
}
