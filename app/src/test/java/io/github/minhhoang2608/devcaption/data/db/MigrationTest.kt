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

  @Test
  fun migrates2To3KeepsUsageAndDefaultsOffline() {
    val v2 = helper.createDatabase("migration-23", 2)
    v2.execSQL("INSERT INTO usage_day(date, openRouterCalls) VALUES('2025-03-01', 5)")
    v2.close()
    val db = helper.runMigrationsAndValidate("migration-23", 3, true, MIGRATION_2_3)
    assertEquals(5, count(db, "SELECT openRouterCalls FROM usage_day WHERE date='2025-03-01'"))
    assertEquals(0, count(db, "SELECT offlineCalls FROM usage_day WHERE date='2025-03-01'"))
    db.close()
  }

  @Test
  fun migrates1To3ThroughBothMigrations() {
    val v1 = helper.createDatabase("migration-13", 1)
    v1.execSQL("INSERT INTO usage_day(date, openRouterCalls) VALUES('2025-03-01', 2)")
    v1.close()
    val db = helper.runMigrationsAndValidate("migration-13", 3, true, MIGRATION_1_2, MIGRATION_2_3)
    assertEquals(2, count(db, "SELECT openRouterCalls FROM usage_day"))
    assertEquals(0, count(db, "SELECT offlineCalls FROM usage_day"))
    db.close()
  }

  @Test
  fun migrates3To4BackfillsTranslationFolded() {
    val v3 = helper.createDatabase("migration-34", 3)
    v3.execSQL(
      "INSERT INTO glossary(term, termFolded, translation) VALUES('deploy','deploy','Triển khai')"
    )
    v3.execSQL("INSERT INTO glossary(term, termFolded) VALUES('merge','merge')")
    v3.close()
    val db = helper.runMigrationsAndValidate("migration-34", 4, true, MIGRATION_3_4)
    db.query("SELECT translationFolded FROM glossary ORDER BY term").use {
      it.moveToFirst()
      assertEquals("trien khai", it.getString(0))
      it.moveToNext()
      assertEquals("", it.getString(0))
    }
    db.close()
  }
}
