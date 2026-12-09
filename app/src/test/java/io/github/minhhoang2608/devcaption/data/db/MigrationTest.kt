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
}
