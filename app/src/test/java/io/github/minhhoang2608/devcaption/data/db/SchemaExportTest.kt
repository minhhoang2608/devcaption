package io.github.minhhoang2608.devcaption.data.db

import java.io.File
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SchemaExportTest {
  @Test
  fun version1SchemaIsCommitted() {
    val file = File("schemas/io.github.minhhoang2608.devcaption.data.db.AppDatabase/1.json")
    assertTrue(file.exists(), "missing ${file.path}")
    val text = file.readText()
    assertTrue(Regex("\"version\":\\s*1").containsMatchIn(text))
    assertTrue("\"tableName\": \"glossary\"" in text)
    assertTrue("\"tableName\": \"usage_day\"" in text)
  }

  @Test
  fun version3SchemaIsCommitted() {
    val file = File("schemas/io.github.minhhoang2608.devcaption.data.db.AppDatabase/3.json")
    assertTrue(file.exists(), "missing ${file.path}")
    val text = file.readText()
    assertTrue(Regex("\"version\":\\s*3").containsMatchIn(text))
    assertTrue("\"columnName\": \"offlineCalls\"" in text)
  }

  @Test
  fun version5SchemaIsCommitted() {
    val file = File("schemas/io.github.minhhoang2608.devcaption.data.db.AppDatabase/5.json")
    assertTrue(file.exists())
    val text = file.readText()
    assertTrue(Regex("\"version\":\\s*5").containsMatchIn(text))
    assertTrue(text.contains("segment_fts"))
  }

  @Test
  fun version7SchemaIsCommitted() {
    val file = File("schemas/io.github.minhhoang2608.devcaption.data.db.AppDatabase/7.json")
    assertTrue(file.exists())
    val text = file.readText()
    assertTrue(Regex("\"version\":\\s*7").containsMatchIn(text))
    assertTrue("\"columnName\": \"summaryStatus\"" in text)
  }
}
