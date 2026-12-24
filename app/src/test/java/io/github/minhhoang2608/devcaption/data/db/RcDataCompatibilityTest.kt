package io.github.minhhoang2608.devcaption.data.db

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Data written by the rc.7 build (database version 6) still shows up with the current code. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RcDataCompatibilityTest {
  @get:Rule
  val helper =
    MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

  @Test
  fun version6DataIsListedWithCorrectCounts() = runBlocking {
    val old = helper.createDatabase("rc-compat", 6)
    old.execSQL(
      "INSERT INTO history(id, source, result, sourceFolded, resultFolded, direction, engine, " +
        "favorite, createdAt) VALUES(7, 'Deploy', 'Triển khai', 'deploy', 'trien khai', " +
        "'EN_VI', 'test', 1, 100)"
    )
    old.execSQL(
      "INSERT INTO session(id, title, titleFolded, startedAt, durationSec, llmCalls, " +
        "offlineCalls) VALUES(3, 'Sprint', 'sprint', 1000, 1500, 1, 1)"
    )
    old.execSQL(
      "INSERT INTO segment(sessionId, speaker, startMs, textEn, textVi, engine, textEnFolded, " +
        "textViFolded) VALUES(3, 0, 0, 'a', 'b', 'Online', 'a', 'b'), " +
        "(3, 1, 10, 'c', 'd', 'Offline', 'c', 'd')"
    )
    old.execSQL(
      "INSERT INTO speaker(sessionId, `index`, name, color, isMe) VALUES(3, 0, 'Sarah', 0, 0)"
    )
    old.close()

    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.build(context, "rc-compat")
    try {
      val h = RoomHistoryRepository(db.historyDao()).observe("", false).first().single()
      assertEquals(7L, h.id)
      assertEquals(true, h.favorite)
      val s = RoomSessionRepository(db.sessionDao()).sessions("").first().single()
      assertEquals(3L, s.id)
      assertEquals(1, s.llmCalls)
      assertEquals(1, s.offlineCalls)
      assertEquals(2, s.speakerCount)
      assertEquals(1500, s.durationSec)
      assertEquals(
        SessionSummaryState.NONE,
        RoomSessionRepository(db.sessionDao()).observeSummary(3).first(),
      )
    } finally {
      db.close()
    }
  }
}
