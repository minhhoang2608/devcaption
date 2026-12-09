package io.github.minhhoang2608.devcaption.domain

/** CSV codec (RFC 4180, UTF-8) for the glossary: `term,translation,keep_english,note`. */
object GlossaryCsv {
  private val BOM: Char = 0xFEFF.toChar()
  const val HEADER = "term,translation,keep_english,note"

  enum class Reason {
    MISSING_TERM,
    BAD_KEEP_ENGLISH,
    WRONG_COLUMN_COUNT,
    UNTERMINATED_QUOTE,
    BAD_HEADER,
  }

  data class CsvRowError(val line: Int, val reason: Reason)

  data class ParseResult(val entries: List<GlossaryEntry>, val errors: List<CsvRowError>)

  fun export(entries: List<GlossaryEntry>): String {
    val sb = StringBuilder(HEADER).append("\r\n")
    for (e in entries) {
      sb.append(quote(e.term)).append(',')
      sb.append(quote(e.translation)).append(',')
      sb.append(if (e.keepEnglish) "true" else "false").append(',')
      sb.append(quote(e.note.orEmpty())).append("\r\n")
    }
    return sb.toString()
  }

  fun exportBytes(entries: List<GlossaryEntry>): ByteArray =
    export(entries).toByteArray(Charsets.UTF_8)

  private fun quote(field: String): String {
    val needs =
      field.any { it == ',' || it == '"' || it == '\r' || it == '\n' } ||
        field.startsWith(' ') ||
        field.endsWith(' ')
    return if (needs) "\"" + field.replace("\"", "\"\"") + "\"" else field
  }

  private class Record(val line: Int, val fields: List<String>, val unterminated: Boolean)

  private fun tokenize(input: String): List<Record> {
    val records = mutableListOf<Record>()
    var fields = mutableListOf<String>()
    val cur = StringBuilder()
    var line = 1
    var startLine = 1
    var inQuotes = false
    var wasQuoted = false
    var hasContent = false
    var i = 0

    fun endRecord(unterminated: Boolean) {
      fields.add(cur.toString())
      cur.setLength(0)
      val blank = fields.size == 1 && fields[0].isEmpty() && !wasQuoted && !unterminated
      if (!blank) records.add(Record(startLine, fields, unterminated))
      fields = mutableListOf()
      wasQuoted = false
      hasContent = false
    }

    while (i < input.length) {
      val c = input[i]
      if (!hasContent && !inQuotes) {
        startLine = line
      }
      if (inQuotes) {
        if (c == '"') {
          if (i + 1 < input.length && input[i + 1] == '"') {
            cur.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          if (c == '\n') line++ else if (c == '\r' && input.getOrNull(i + 1) != '\n') line++
          cur.append(c)
        }
      } else {
        when {
          c == '"' && cur.isEmpty() && !wasQuoted -> {
            inQuotes = true
            wasQuoted = true
            hasContent = true
          }
          c == ',' -> {
            fields.add(cur.toString())
            cur.setLength(0)
            wasQuoted = false
            hasContent = true
          }
          c == '\r' || c == '\n' -> {
            if (c == '\r' && input.getOrNull(i + 1) == '\n') i++
            endRecord(false)
            line++
          }
          else -> {
            cur.append(c)
            hasContent = true
          }
        }
      }
      i++
    }
    if (inQuotes) {
      endRecord(true)
    } else if (hasContent || cur.isNotEmpty() || fields.isNotEmpty()) {
      endRecord(false)
    }
    return records
  }

  fun parse(text: String): ParseResult {
    val records = tokenize(text.removePrefix(BOM.toString()))
    val expected = HEADER.split(',')
    val header = records.firstOrNull()
    if (header == null || header.fields.map { it.trim().lowercase() } != expected) {
      return ParseResult(emptyList(), listOf(CsvRowError(1, Reason.BAD_HEADER)))
    }
    val entries = mutableListOf<GlossaryEntry>()
    val errors = mutableListOf<CsvRowError>()
    for (r in records.drop(1)) {
      val reason =
        when {
          r.unterminated -> Reason.UNTERMINATED_QUOTE
          r.fields.size != expected.size -> Reason.WRONG_COLUMN_COUNT
          r.fields[0].isBlank() -> Reason.MISSING_TERM
          else -> null
        }
      if (reason != null) {
        errors.add(CsvRowError(r.line, reason))
        continue
      }
      val keep =
        when (r.fields[2].trim().lowercase()) {
          "true" -> true
          "false" -> false
          else -> {
            errors.add(CsvRowError(r.line, Reason.BAD_KEEP_ENGLISH))
            continue
          }
        }
      entries.add(
        GlossaryEntry(
          term = r.fields[0].trim(),
          translation = r.fields[1],
          keepEnglish = keep,
          note = r.fields[3].ifEmpty { null },
        )
      )
    }
    return ParseResult(entries, errors)
  }
}
