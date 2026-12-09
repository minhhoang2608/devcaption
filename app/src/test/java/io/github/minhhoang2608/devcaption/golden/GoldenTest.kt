package io.github.minhhoang2608.devcaption.golden

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.TestFactory

/** One dynamic test per JSON file under tests/golden. Excluded from testDebugUnitTest. */
@Tag("golden")
class GoldenTest {
  @TestFactory
  fun golden(): List<DynamicTest> = goldenTests(GoldenLoader.defaultRoot(), GoldenHandlers.registry)
}

fun goldenTests(root: File, registry: Map<String, GoldenHandler>): List<DynamicTest> =
  GoldenLoader.jsonFiles(root).map { file ->
    val rel = GoldenLoader.relativePath(file, root)
    val loaded = runCatching { GoldenLoader.load(file, root) }
    val case = loaded.getOrNull()
    val display = if (case != null) "${case.domain}/${file.name} – ${case.name}" else rel
    DynamicTest.dynamicTest(display) {
      if (case == null) throw loaded.exceptionOrNull()!!
      val handler =
        registry[case.domain]
          ?: Assumptions.abort<Nothing>("no handler for domain '${case.domain}' yet")
      assertEquals(case.expected, handler(case.input), case.relativePath)
    }
  }
