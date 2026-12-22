package io.github.minhhoang2608.devcaption.data.image

import io.github.minhhoang2608.devcaption.domain.image.ImageOpenError
import java.io.File
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ImageNoSensitiveLogTest {
  @Test
  fun errorMessageHasNoUri() {
    val e = ImageOpenError("Cannot open image", RuntimeException("content://x/secret"))
    assertFalse(e.message!!.contains("content://"))
  }

  @Test
  fun imagePackageHasNoLogCalls() {
    val dir = File("src/main/java/io/github/minhhoang2608/devcaption/data/image")
    val files = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
    assertTrue(files.isNotEmpty())
    val banned = Regex("""\bLog\.|println\(|Timber""")
    files.forEach { assertFalse(banned.containsMatchIn(it.readText()), it.name) }
  }
}
