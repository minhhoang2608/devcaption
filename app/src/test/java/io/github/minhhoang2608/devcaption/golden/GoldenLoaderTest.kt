package io.github.minhhoang2608.devcaption.golden

import java.io.File
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.opentest4j.AssertionFailedError
import org.opentest4j.TestAbortedException

class GoldenLoaderTest {
  @TempDir lateinit var root: File

  private fun write(path: String, text: String) {
    File(root, path).apply { parentFile.mkdirs() }.writeText(text, Charsets.UTF_8)
  }

  private fun valid(name: String = "n", out: String = "x") =
    """{"name":"$name","input":{"op":"a"},"expected":{"v":"$out"}}"""

  @Test
  fun factoryCreatesOneTestPerJsonFile() {
    write("a/1.json", valid())
    write("a/2.json", valid())
    write("b/3.json", valid())
    write("README.md", "# readme")
    assertEquals(3, goldenTests(root, mapOf()).size)
  }

  @Test
  fun loadAllSetsDomainAndSortsByPath() {
    write("b/2.json", valid("two"))
    write("a/1.json", valid("one"))
    write("root.json", valid("r"))
    val cases = GoldenLoader.loadAll(root)
    assertEquals(listOf("a/1.json", "b/2.json", "root.json"), cases.map { it.relativePath })
    assertEquals(listOf("a", "b", ""), cases.map { it.domain })
  }

  @Test
  fun caseWithoutHandlerIsSkipped() {
    write("a/1.json", valid())
    goldenTests(root, mapOf()).forEach {
      assertThrows<TestAbortedException> { it.executable.execute() }
    }
  }

  @Test
  fun caseWithHandlerComparesExpected() {
    write("a/ok.json", valid(out = "x"))
    write("a/bad.json", valid(out = "y"))
    val handler: GoldenHandler = { JsonObject(mapOf("v" to JsonPrimitive("x"))) }
    val tests =
      goldenTests(root, mapOf("a" to handler)).associateBy {
        it.displayName.substringAfter("/").substringBefore(" ")
      }
    tests.getValue("ok.json").executable.execute()
    val e = assertThrows<AssertionFailedError> { tests.getValue("bad.json").executable.execute() }
    assertTrue(e.message!!.contains("a/bad.json"))
  }

  @Test
  fun registryIsKeyedByFolder() {
    write("rate-limit/1.json", valid(out = "x"))
    write("glossary/1.json", valid(out = "x"))
    val handler: GoldenHandler = { JsonObject(mapOf("v" to JsonPrimitive("x"))) }
    goldenTests(root, mapOf("rate-limit" to handler)).forEach {
      if (it.displayName.startsWith("rate-limit/")) it.executable.execute()
      else assertThrows<TestAbortedException> { it.executable.execute() }
    }
  }

  @Test
  fun malformedJsonFailsNamingFile() {
    write("a/bad.json", "{ nope")
    val t = goldenTests(root, mapOf()).single()
    assertTrue(t.displayName.contains("a/bad.json"))
    val e = assertThrows<GoldenFormatException> { t.executable.execute() }
    assertTrue(e.message!!.contains("a/bad.json"))
  }

  @Test
  fun missingExpectedFailsNamingFile() {
    write("a/x.json", """{"name":"n","input":{}}""")
    val e = assertThrows<GoldenFormatException> { GoldenLoader.loadAll(root) }
    assertTrue(e.message!!.contains("a/x.json"))
  }

  @Test
  fun nonObjectRootFailsNamingFile() {
    write("a/y.json", "[1,2]")
    val e = assertThrows<GoldenFormatException> { GoldenLoader.loadAll(root) }
    assertTrue(e.message!!.contains("a/y.json"))
  }

  @Test
  fun missingDirectoryIsClear() {
    assertThrows<IllegalStateException> { GoldenLoader.jsonFiles(File(root, "nope")) }
  }
}
