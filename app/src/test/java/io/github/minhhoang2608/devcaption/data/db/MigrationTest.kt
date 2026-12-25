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

  @Test
  fun migrates4To5KeepsExistingDataAndAddsSessionTables() {
    val v3 = helper.createDatabase("migration-45", 4)
    v3.execSQL("INSERT INTO glossary(term, termFolded, keepEnglish) VALUES('Deploy','deploy',0)")
    v3.execSQL("INSERT INTO usage_day(date, openRouterCalls) VALUES('2026-12-09', 4)")
    v3.execSQL(
      "INSERT INTO history(source, result, sourceFolded, resultFolded, direction, engine, " +
        "favorite, createdAt) VALUES('a','Triển khai','a','trien khai','EN_VI','x',0,1)"
    )
    v3.close()

    val db = helper.runMigrationsAndValidate("migration-45", 5, true, MIGRATION_4_5)
    assertEquals(1, count(db, "SELECT COUNT(*) FROM glossary"))
    assertEquals(4, count(db, "SELECT openRouterCalls FROM usage_day"))
    assertEquals(1, count(db, "SELECT COUNT(*) FROM history_fts WHERE history_fts MATCH 'trien*'"))
    assertEquals(0, count(db, "SELECT COUNT(*) FROM session"))
    assertEquals(0, count(db, "SELECT COUNT(*) FROM segment"))

    db.execSQL("PRAGMA foreign_keys=ON")
    db.execSQL("INSERT INTO session(id, title, titleFolded, startedAt) VALUES(1,'Họp','hop',1)")
    db.execSQL(
      "INSERT INTO segment(sessionId, speaker, startMs, textEn, textVi, engine, textEnFolded, " +
        "textViFolded) VALUES(1,0,0,'deploy','Triển khai','Online','deploy','trien khai')"
    )
    assertEquals(1, count(db, "SELECT COUNT(*) FROM segment_fts WHERE segment_fts MATCH 'trien*'"))
    db.execSQL("DELETE FROM session WHERE id = 1")
    assertEquals(0, count(db, "SELECT COUNT(*) FROM segment"))
    assertEquals(0, count(db, "SELECT COUNT(*) FROM segment_fts WHERE segment_fts MATCH 'trien*'"))
    db.close()
  }

  @Test
  fun migrates1To5ThroughAllMigrations() {
    val v1 = helper.createDatabase("migration-15", 1)
    v1.execSQL("INSERT INTO usage_day(date, openRouterCalls) VALUES('2025-03-01', 2)")
    v1.close()
    val db =
      helper.runMigrationsAndValidate(
        "migration-15",
        5,
        true,
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
      )
    assertEquals(2, count(db, "SELECT openRouterCalls FROM usage_day"))
    assertEquals(0, count(db, "SELECT COUNT(*) FROM session"))
    db.close()
  }

  @Test
  fun migrates1To6ThroughAllMigrations() {
    val v1 = helper.createDatabase("migration-16", 1)
    v1.execSQL("INSERT INTO usage_day(date, openRouterCalls) VALUES('2025-03-01', 2)")
    v1.close()
    val db =
      helper.runMigrationsAndValidate(
        "migration-16",
        6,
        true,
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
      )
    assertEquals(2, count(db, "SELECT openRouterCalls FROM usage_day"))
    db.execSQL("INSERT INTO session(id, title, titleFolded, startedAt) VALUES(1, 'S', 's', 10)")
    db.execSQL("INSERT INTO speaker(sessionId, `index`, name, color) VALUES(1, 0, 'Sarah', 0)")
    assertEquals(1, count(db, "SELECT COUNT(*) FROM speaker"))
    db.close()
  }

  @Test
  fun migrates1To5KeepsSonioxSeconds() {
    val v1 = helper.createDatabase("migration-15s", 1)
    v1.execSQL(
      "INSERT INTO usage_day(date, openRouterCalls, deepgramSeconds, sonioxSeconds) " +
        "VALUES('2025-03-01', 3, 120, 45)"
    )
    v1.close()
    val db =
      helper.runMigrationsAndValidate(
        "migration-15s",
        5,
        true,
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
      )
    assertEquals(3, count(db, "SELECT openRouterCalls FROM usage_day"))
    assertEquals(120, count(db, "SELECT deepgramSeconds FROM usage_day"))
    assertEquals(45, count(db, "SELECT sonioxSeconds FROM usage_day"))
    db.close()
  }

  @Test
  fun migrates4To5DefaultsSonioxSecondsToZero() {
    val v4 = helper.createDatabase("migration-45s", 4)
    v4.execSQL("INSERT INTO usage_day(date, openRouterCalls) VALUES('2025-03-01', 1)")
    v4.close()
    val db = helper.runMigrationsAndValidate("migration-45s", 5, true, MIGRATION_4_5)
    assertEquals(0, count(db, "SELECT sonioxSeconds FROM usage_day"))
    db.close()
  }

  @Test
  fun migrates5To6KeepsSessionsAndAddsSpeakerTable() {
    val v5 = helper.createDatabase("migration-56", 5)
    v5.execSQL(
      "INSERT INTO session(id, title, titleFolded, startedAt) VALUES(1, 'Sprint', 'sprint', 10)"
    )
    v5.execSQL(
      "INSERT INTO segment(sessionId, speaker, startMs, textEn, textVi, engine, textEnFolded, " +
        "textViFolded) VALUES(1, 1, 0, 'Deploy now', 'Triển khai', 'Online', 'deploy now', 'trien khai')"
    )
    v5.close()

    val db = helper.runMigrationsAndValidate("migration-56", 6, true, MIGRATION_5_6)
    assertEquals(1, count(db, "SELECT COUNT(*) FROM session"))
    assertEquals(1, count(db, "SELECT COUNT(*) FROM segment"))
    assertEquals(1, count(db, "SELECT COUNT(*) FROM segment_fts WHERE segment_fts MATCH 'deploy*'"))
    assertEquals(0, count(db, "SELECT COUNT(*) FROM speaker"))
    db.execSQL("INSERT INTO speaker(sessionId, `index`, name, color) VALUES(1, 1, 'Sarah', 1)")
    assertEquals(0, count(db, "SELECT isMe FROM speaker"))
    db.close()
  }

  @Test
  fun migrates6To7KeepsRowsAndDefaultsSummaryNone() {
    val v6 = helper.createDatabase("migration-67", 6)
    v6.execSQL(
      "INSERT INTO session(id, title, titleFolded, startedAt) VALUES(1, 'Sprint', 'sprint', 10)"
    )
    v6.execSQL(
      "INSERT INTO segment(sessionId, speaker, startMs, textEn, textVi, engine, textEnFolded, " +
        "textViFolded) VALUES(1, 1, 0, 'Deploy now', 'Triển khai', 'Online', 'deploy now', 'trien khai')"
    )
    v6.execSQL("INSERT INTO speaker(sessionId, `index`, name, color) VALUES(1, 1, 'Sarah', 1)")
    v6.close()

    val db = helper.runMigrationsAndValidate("migration-67", 7, true, MIGRATION_6_7)
    assertEquals(1, count(db, "SELECT COUNT(*) FROM session"))
    assertEquals(1, count(db, "SELECT COUNT(*) FROM segment"))
    assertEquals(1, count(db, "SELECT COUNT(*) FROM speaker"))
    assertEquals(1, count(db, "SELECT COUNT(*) FROM session WHERE summaryStatus = 'NONE'"))
    assertEquals(
      1,
      count(
        db,
        "SELECT COUNT(*) FROM session WHERE summaryText IS NULL AND summaryError IS NULL " +
          "AND summaryUpdatedAt IS NULL",
      ),
    )
    db.close()
  }

  @Test
  fun migrates1To8ThroughAllMigrations() {
    val v1 = helper.createDatabase("migration-17", 1)
    v1.execSQL("INSERT INTO usage_day(date, openRouterCalls) VALUES('2025-03-01', 2)")
    v1.close()
    val db =
      helper.runMigrationsAndValidate(
        "migration-17",
        8,
        true,
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
      )
    assertEquals(2, count(db, "SELECT openRouterCalls FROM usage_day"))
    db.execSQL("INSERT INTO session(id, title, titleFolded, startedAt) VALUES(1, 'S', 's', 10)")
    assertEquals(1, count(db, "SELECT COUNT(*) FROM session WHERE summaryStatus = 'NONE'"))
    db.close()
  }

  @Test
  fun migrates7To8KeepsSessionsVisible() {
    val v7 = helper.createDatabase("migration-78", 7)
    v7.execSQL(
      "INSERT INTO session(id, title, titleFolded, startedAt) VALUES(1, 'Sprint', 'sprint', 10)"
    )
    v7.close()
    val db = helper.runMigrationsAndValidate("migration-78", 8, true, MIGRATION_7_8)
    assertEquals(1, count(db, "SELECT COUNT(*) FROM session WHERE pendingDeleteAt IS NULL"))
    db.close()
  }
}
