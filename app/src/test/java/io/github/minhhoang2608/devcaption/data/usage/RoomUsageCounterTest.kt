package io.github.minhhoang2608.devcaption.data.usage

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.db.AppDatabase
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import java.time.Instant
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomUsageCounterTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private lateinit var db: AppDatabase
  private val settings = FakeSettingsRepository()
  private lateinit var counter: RoomUsageCounter
  private val day1 = Instant.parse("2025-03-01T10:00:00Z")

  @Before
  fun setUp() {
    db = AppDatabase.inMemory(context)
    counter = RoomUsageCounter(db.usageDayDao(), settings)
  }

  @After fun tearDown() = db.close()

  @Test
  fun countsAndRemaining() = runBlocking {
    repeat(3) { counter.record(day1) }
    val u = counter.usage(day1)
    assertEquals(3, u.calls)
    assertEquals(997, u.remaining)
  }

  @Test
  fun utcMidnightSplitsDaysEvenInVietnamZone() = runBlocking {
    val old = TimeZone.getDefault()
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    try {
      counter.record(Instant.parse("2025-03-01T23:59:59Z"))
      counter.record(Instant.parse("2025-03-02T00:00:00Z"))
    } finally {
      TimeZone.setDefault(old)
    }
    assertEquals(1, db.usageDayDao().get("2025-03-01")?.openRouterCalls)
    assertEquals(1, db.usageDayDao().get("2025-03-02")?.openRouterCalls)
  }

  @Test
  fun remainingStopsAtZeroAndCapIsReadLive() = runBlocking {
    settings.setDailyCap(2)
    repeat(2) { counter.record(day1) }
    assertEquals(0, counter.usage(day1).remaining)
    counter.record(day1)
    assertEquals(0, counter.usage(day1).remaining)
    settings.setDailyCap(10)
    assertEquals(7, counter.usage(day1).remaining)
  }

  @Test
  fun survivesRestartOnFileDatabase() = runBlocking {
    val name = "usage-counter-test.db"
    context.deleteDatabase(name)
    var file = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
    val c1 = RoomUsageCounter(file.usageDayDao(), settings)
    c1.record(day1)
    c1.record(day1)
    file.close()
    file = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
    try {
      assertEquals(2, RoomUsageCounter(file.usageDayDao(), settings).usage(day1).calls)
    } finally {
      file.close()
      context.deleteDatabase(name)
    }
  }

  @Test
  fun deepgramSecondsAddUpAndRejectNegative() = runBlocking {
    counter.recordDeepgramSeconds(day1, 30)
    counter.recordDeepgramSeconds(day1, 45)
    assertEquals(75, counter.lastDays(day1, 1).single().deepgramSeconds)
    assertThrows(IllegalArgumentException::class.java) {
      runBlocking { counter.recordDeepgramSeconds(day1, -1) }
    }
    Unit
  }

  @Test
  fun sonioxSecondsAddUpAndRejectNegative() = runBlocking {
    counter.record(day1)
    counter.recordDeepgramSeconds(day1, 20)
    counter.recordSonioxSeconds(day1, 40)
    counter.recordSonioxSeconds(day1, 50)
    val d = counter.lastDays(day1, 1).single()
    assertEquals(90, d.sonioxSeconds)
    assertEquals(1.5, d.sonioxMinutes, 0.0)
    assertEquals(20, d.deepgramSeconds)
    assertEquals(1, d.llmCalls)
    assertThrows(IllegalArgumentException::class.java) {
      runBlocking { counter.recordSonioxSeconds(day1, -1) }
    }
    Unit
  }

  @Test
  fun sonioxSplitsAtUtcMidnight() = runBlocking {
    val old = TimeZone.getDefault()
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    try {
      counter.recordSonioxSeconds(Instant.parse("2026-12-09T23:59:59Z"), 10)
      counter.recordSonioxSeconds(Instant.parse("2026-12-10T00:00:01Z"), 20)
    } finally {
      TimeZone.setDefault(old)
    }
    assertEquals(10L, db.usageDayDao().get("2026-12-09")?.sonioxSeconds)
    assertEquals(20L, db.usageDayDao().get("2026-12-10")?.sonioxSeconds)
  }

  @Test
  fun lastDaysReportsSonioxPerDayZeroFilled() = runBlocking {
    counter.recordSonioxSeconds(day1.minusSeconds(6 * 86_400), 60)
    counter.recordSonioxSeconds(day1, 30)
    val days = counter.lastDays(day1)
    assertEquals(7, days.size)
    assertEquals(listOf(60, 0, 0, 0, 0, 0, 30), days.map { it.sonioxSeconds })
  }

  @Test
  fun lastDaysIsZeroFilledAndConsecutive() = runBlocking {
    counter.record(day1)
    val days = counter.lastDays(Instant.parse("2025-03-03T00:00:00Z"), 7)
    assertEquals(
      listOf(
        "2025-02-25",
        "2025-02-26",
        "2025-02-27",
        "2025-02-28",
        "2025-03-01",
        "2025-03-02",
        "2025-03-03",
      ),
      days.map { it.date },
    )
    assertEquals(1, days[4].llmCalls)
    assertEquals(0, days[0].llmCalls)
  }

  @Test
  fun llmCallsSplitAtUtcMidnight() = runBlocking {
    val old = TimeZone.getDefault()
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    try {
      repeat(3) { counter.record(Instant.parse("2025-03-01T23:30:00Z")) }
      repeat(2) { counter.record(Instant.parse("2025-03-02T00:30:00Z")) }
    } finally {
      TimeZone.setDefault(old)
    }
    val days = counter.lastDays(Instant.parse("2025-03-02T00:30:00Z"), 2)
    assertEquals(listOf("2025-03-01", "2025-03-02"), days.map { it.date })
    assertEquals(listOf(3, 2), days.map { it.llmCalls })
  }

  @Test
  fun recordOfflineIncrementsOfflineOnly() = runBlocking {
    counter.recordOffline(day1)
    counter.recordOffline(day1)
    val d = counter.lastDays(day1, 1).single()
    assertEquals(2, d.offlineCalls)
    assertEquals(0, d.llmCalls)
    assertEquals(0, d.deepgramSeconds)
    assertEquals(0, counter.usage(day1).calls)
  }

  @Test
  fun lastDaysEmptyIsSevenZeroEntriesAcrossYearBoundary() = runBlocking {
    val days = counter.lastDays(Instant.parse("2026-01-01T00:30:00Z"), 7)
    assertEquals(
      listOf(
        "2025-12-26",
        "2025-12-27",
        "2025-12-28",
        "2025-12-29",
        "2025-12-30",
        "2025-12-31",
        "2026-01-01",
      ),
      days.map { it.date },
    )
    assertEquals(0, days.sumOf { it.llmCalls + it.offlineCalls + it.deepgramSeconds })
  }

  @Test
  fun lastDaysReportsOfflineInWindow() = runBlocking {
    counter.recordOffline(Instant.parse("2025-12-31T12:00:00Z"))
    counter.recordOffline(Instant.parse("2026-01-01T00:10:00Z"))
    val days = counter.lastDays(Instant.parse("2026-01-01T00:30:00Z"), 7)
    assertEquals(1, days[5].offlineCalls)
    assertEquals(1, days[6].offlineCalls)
    assertEquals(0, days[0].offlineCalls)
  }

  @Test
  fun deepgramMinutesAddUp() = runBlocking {
    counter.recordDeepgramSeconds(day1, 90)
    assertEquals(1.5, counter.lastDays(day1, 1).single().deepgramMinutes, 0.0001)
    counter.recordDeepgramSeconds(day1, 90)
    assertEquals(3.0, counter.lastDays(day1, 1).single().deepgramMinutes, 0.0001)
  }
}
