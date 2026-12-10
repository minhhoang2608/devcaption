package io.github.minhhoang2608.devcaption.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Add a test per version bump, e.g. `helper.runMigrationsAndValidate("migration-test", 2, true,
 * MIGRATION_1_2)`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
  @get:Rule
  val helper =
    MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

  @Test
  fun opensVersion1() {
    val db = helper.createDatabase("migration-test", 1)
    db.execSQL("INSERT INTO usage_day(date) VALUES('2026-12-09')")
    db.query("SELECT COUNT(*) FROM usage_day").use {
      it.moveToFirst()
      assertEquals(1, it.getInt(0))
    }
    db.close()
  }

  private fun count(db: androidx.sqlite.db.SupportSQLiteDatabase, sql: String): Int =
    db.query(sql).use {
      it.moveToFirst()
      it.getInt(0)
    }

  @Test
  fun migrates1To2KeepsGlossaryAndUsage() {
    val v1 = helper.createDatabase("migration-12", 1)
    v1.execSQL("INSERT INTO glossary(term, termFolded, keepEnglish) VALUES('Deploy','deploy',0)")
    v1.execSQL("INSERT INTO glossary(term, termFolded, keepEnglish) VALUES('Merge','merge',0)")
    v1.execSQL("INSERT INTO usage_day(date) VALUES('2026-12-09')")
    v1.close()

    val db = helper.runMigrationsAndValidate("migration-12", 2, true, MIGRATION_1_2)
    assertEquals(2, count(db, "SELECT COUNT(*) FROM glossary"))
    assertEquals(1, count(db, "SELECT COUNT(*) FROM usage_day"))
    assertEquals(0, count(db, "SELECT COUNT(*) FROM history"))
    db.execSQL(
      "INSERT INTO history(source, result, sourceFolded, resultFolded, direction, engine, " +
        "favorite, createdAt) VALUES('a','Triển khai','a','trien khai','EN_VI','x',0,1)"
    )
    assertEquals(1, count(db, "SELECT COUNT(*) FROM history_fts WHERE history_fts MATCH 'trien*'"))
    db.close()
  }
}
