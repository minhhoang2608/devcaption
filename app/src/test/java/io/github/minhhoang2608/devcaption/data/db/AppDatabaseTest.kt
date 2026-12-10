package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseTest {
  private lateinit var db: AppDatabase

  @Before
  fun setUp() {
    val context: Context = ApplicationProvider.getApplicationContext()
    db = AppDatabase.inMemory(context)
  }

  @After fun tearDown() = db.close()

  private fun tables(): List<String> =
    db.openHelper.writableDatabase.query("SELECT name FROM sqlite_master WHERE type='table'").use {
      c ->
      buildList { while (c.moveToNext()) add(c.getString(0)) }
    }

  @Test
  fun buildsInMemory() {
    assertNotNull(db.glossaryDao())
    assertNotNull(db.usageDayDao())
    assertNotNull(db.historyDao())
    val t = tables()
    assert("glossary" in t && "usage_day" in t && "history" in t && "history_fts" in t) {
      "tables: $t"
    }
  }

  private fun insertTerm(term: String) =
    db.openHelper.writableDatabase.execSQL(
      "INSERT INTO glossary(term, termFolded, keepEnglish) VALUES(?, ?, 0)",
      arrayOf(term, term.lowercase()),
    )

  @Test
  fun glossaryTermUniqueIgnoringCase() {
    insertTerm("Deploy")
    insertTerm("Merge")
    assertThrows(SQLiteConstraintException::class.java) { insertTerm("deploy") }
  }

  @Test
  fun usageDayDefaults() {
    val sql = db.openHelper.writableDatabase
    sql.execSQL("INSERT INTO usage_day(date) VALUES('2026-12-09')")
    sql.query("SELECT date, openRouterCalls, deepgramSeconds, sonioxSeconds FROM usage_day").use {
      assert(it.moveToFirst())
      assertEquals("2026-12-09", it.getString(0))
      assertEquals(0, it.getInt(1))
      assertEquals(0L, it.getLong(2))
      assertEquals(0L, it.getLong(3))
    }
    assertThrows(SQLiteConstraintException::class.java) {
      sql.execSQL("INSERT INTO usage_day(date) VALUES('2026-12-09')")
    }
  }
}
