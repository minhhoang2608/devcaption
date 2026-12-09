package io.github.minhhoang2608.devcaption.golden

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class GoldenFormatException(message: String) : RuntimeException(message)

object GoldenLoader {
  /** Root folder from the `golden.dir` system property set by the `goldenTest` task. */
  fun defaultRoot(): File {
    val path =
      System.getProperty("golden.dir")
        ?: throw IllegalStateException(
          "System property golden.dir is not set; run ./gradlew goldenTest"
        )
    return File(path)
  }

  fun jsonFiles(root: File): List<File> {
    check(root.isDirectory) { "Golden directory does not exist: ${root.path}" }
    return root
      .walkTopDown()
      .filter { it.isFile && it.extension == "json" }
      .sortedBy { relativePath(it, root) }
      .toList()
  }

  fun relativePath(file: File, root: File): String = file.relativeTo(root).invariantSeparatorsPath

  fun loadAll(root: File): List<GoldenCase> = jsonFiles(root).map { load(it, root) }

  fun load(file: File, root: File): GoldenCase {
    val rel = relativePath(file, root)
    val element =
      try {
        Json.parseToJsonElement(file.readText(Charsets.UTF_8))
      } catch (e: Exception) {
        throw GoldenFormatException("$rel: invalid JSON (${e.message})")
      }
    val obj = element as? JsonObject ?: throw GoldenFormatException("$rel: root is not an object")
    val nameElement = obj["name"]
    val name =
      (nameElement as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: throw GoldenFormatException("$rel: missing or non-string \"name\"")
    val input =
      obj["input"] as? JsonObject
        ?: throw GoldenFormatException("$rel: missing or non-object \"input\"")
    val expected =
      obj["expected"] as? JsonObject
        ?: throw GoldenFormatException("$rel: missing or non-object \"expected\"")
    val domain = rel.substringBefore('/', missingDelimiterValue = "")
    return GoldenCase(domain, rel, name, input, expected)
  }
}
