package io.github.minhhoang2608.devcaption.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.data.db.RoomSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SummaryFailure
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Summary storage behaves the same in Room (in-memory, no network) and in the Fake. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionSummaryRepositoryTest {
  private val text = "Tóm tắt: triển khai xong.\n```kotlin\nval x = 1\n```"

  private fun both(block: suspend (SessionRepository) -> Unit) = runTest {
    val db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    try {
      block(RoomSessionRepository(db.sessionDao()) { 5_000 })
    } finally {
      db.close()
    }
    block(FakeSessionRepository.empty())
  }

  @Test
  fun newSessionHasNoneAndUnknownIsNull() = both { repo ->
    val id = repo.startSession(1)
    assertEquals(SessionSummaryState.NONE, repo.observeSummary(id).first())
    assertNull(repo.observeSummary(999).first())
  }

  @Test
  fun saveSummaryReadsBackUnchanged() = both { repo ->
    val id = repo.startSession(1)
    repo.saveSummary(id, text)
    val s = repo.observeSummary(id).first()!!
    assertEquals(text, s.text)
    assertEquals(SummaryStatus.READY, s.status)
    assertNull(s.errorReason)
  }

  @Test
  fun pendingThenReadyIsEmitted() = both { repo ->
    val id = repo.startSession(1)
    repo.observeSummary(id).test {
      assertEquals(SummaryStatus.NONE, awaitItem()!!.status)
      repo.setSummaryPending(id)
      assertEquals(SummaryStatus.PENDING, awaitItem()!!.status)
      repo.saveSummary(id, text)
      val ready = awaitItem()!!
      assertEquals(SummaryStatus.READY, ready.status)
      assertEquals(text, ready.text)
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(SummaryStatus.READY, repo.observeSummary(id).first()!!.status)
  }

  @Test
  fun pendingThenFailedKeepsOldTextAndReason() = both { repo ->
    val id = repo.startSession(1)
    repo.saveSummary(id, text)
    repo.observeSummary(id).test {
      assertEquals(SummaryStatus.READY, awaitItem()!!.status)
      repo.setSummaryPending(id)
      val pending = awaitItem()!!
      assertEquals(SummaryStatus.PENDING, pending.status)
      assertEquals(text, pending.text)
      repo.saveSummaryFailure(id, SummaryFailure.NO_NETWORK)
      val failed = awaitItem()!!
      assertEquals(SummaryStatus.FAILED, failed.status)
      assertEquals(SummaryFailure.NO_NETWORK, failed.errorReason)
      assertEquals(text, failed.text)
      cancelAndIgnoreRemainingEvents()
    }
    val persisted = repo.observeSummary(id).first()!!
    assertEquals(SummaryFailure.NO_NETWORK, persisted.errorReason)
  }

  @Test
  fun unknownSessionWritesAreNoOps() = both { repo ->
    repo.setSummaryPending(42)
    repo.saveSummary(42, text)
    repo.saveSummaryFailure(42, SummaryFailure.API_ERROR)
    assertNull(repo.observeSummary(42).first())
  }

  @Test
  fun deleteSessionRemovesSummary() = both { repo ->
    val id = repo.startSession(1)
    repo.saveSummary(id, text)
    repo.deleteSession(id)
    assertNull(repo.observeSummary(id).first())
  }

  @Test
  fun roomStampsUpdatedAtFromClock() = runTest {
    val db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    try {
      val repo = RoomSessionRepository(db.sessionDao()) { 7_777 }
      val id = repo.startSession(1)
      repo.saveSummary(id, text)
      assertEquals(7_777L, repo.observeSummary(id).first()!!.updatedAt)
      db.openHelper.readableDatabase
        .query("SELECT COUNT(*) FROM session WHERE summaryText IS NOT NULL")
        .use {
          it.moveToFirst()
          assertEquals(1, it.getInt(0))
        }
      repo.deleteSession(id)
      db.openHelper.readableDatabase
        .query("SELECT COUNT(*) FROM session WHERE summaryText IS NOT NULL")
        .use {
          it.moveToFirst()
          assertEquals(0, it.getInt(0))
        }
    } finally {
      db.close()
    }
  }
}
