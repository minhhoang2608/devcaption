package io.github.minhhoang2608.devcaption.data.db

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards upgrades from v1.0.0-rc.7: the rc.7 schema file stays untouched; later versions add
 * migrations.
 */
class RcUpgradeSafetyTest {
  private val schemas =
    File("schemas").listFiles { f -> f.isDirectory }!!.single().listFiles()!!.map { it.name }

  @Test
  fun schemaVersionsAreContiguousUpToCurrent() {
    assertTrue(schemas.contains("6.json") && schemas.contains("7.json"))
    assertEquals(
      "Schema bumped: add a migration, a migration test and update this expected version",
      7,
      schemas.maxOf { it.removeSuffix(".json").toInt() },
    )
  }

  @Test
  fun version6IdentityHash_matchesRc7() {
    val dir = File("schemas").listFiles { f -> f.isDirectory }!!.single()
    val text = File(dir, "6.json").readText()
    assertTrue(text.contains("\"identityHash\": \"3f5dafd1e21786a90c8e598baaaf940a\""))
  }
}
