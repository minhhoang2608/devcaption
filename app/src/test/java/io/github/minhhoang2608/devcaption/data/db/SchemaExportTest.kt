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
  fun version4SchemaIsCommitted() {
    val file = File("schemas/io.github.minhhoang2608.devcaption.data.db.AppDatabase/4.json")
    assertTrue(file.exists(), "missing ${file.path}")
    val text = file.readText()
    assertTrue(Regex("\"version\":\\s*4").containsMatchIn(text))
    assertTrue("\"columnName\": \"translationFolded\"" in text)
  }
}
