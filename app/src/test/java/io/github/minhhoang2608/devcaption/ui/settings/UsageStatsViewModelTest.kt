package io.github.minhhoang2608.devcaption.ui.settings

import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.DailyUsage
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.UsageToday
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UsageStatsViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val day1 = Instant.parse("2025-03-01T08:00:00Z")
  private val day2 = Instant.parse("2025-03-02T09:00:00Z")
  private val clock = Clock.fixed(Instant.parse("2025-03-02T10:00:00Z"), ZoneOffset.UTC)
  private val counter = FakeUsageCounter()

  @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterEach fun tearDown() = Dispatchers.resetMain()

  private suspend fun TestScope.rows(c: UsageCounter = counter): List<UsageDayRow> {
    val vm = UsageStatsViewModel(c, clock, dispatcher)
    advanceUntilIdle()
    assertFalse(vm.state.value.loading)
    return vm.state.value.rows
  }

  @Test
  fun showsCallsOnMatchingDays() =
    runTest(dispatcher) {
      repeat(3) { counter.record(day1) }
      repeat(2) { counter.record(day2) }
      val r = rows()
      assertEquals(7, r.size)
      assertEquals("2025-03-02", r[0].date)
      assertEquals(2, r[0].llmCalls)
      assertEquals("2025-03-01", r[1].date)
      assertEquals(3, r[1].llmCalls)
      assertEquals(0, r.drop(2).sumOf { it.llmCalls })
    }

  @Test
  fun offlineCallsSeparateFromLlm() =
    runTest(dispatcher) {
      repeat(4) { counter.recordOffline(day2) }
      counter.record(day2)
      val r = rows()[0]
      assertEquals(4, r.offlineCalls)
      assertEquals(1, r.llmCalls)
    }

  @Test
  fun deepgramSecondsAsMinutesOneDecimal() =
    runTest(dispatcher) {
      counter.recordDeepgramSeconds(day2, 90)
      counter.recordDeepgramSeconds(day1, 30)
      val r = rows()
      assertEquals("1.5", r[0].deepgramMinutes)
      assertEquals("0.5", r[1].deepgramMinutes)
      assertEquals("0.0", r[2].deepgramMinutes)
    }

  @Test
  fun sonioxSecondsAsMinutesLikeDeepgram() =
    runTest(dispatcher) {
      counter.recordSonioxSeconds(day2, 90)
      counter.recordDeepgramSeconds(day2, 90)
      counter.recordSonioxSeconds(day1, 30)
      val r = rows()
      assertEquals("1.5", r[0].sonioxMinutes)
      assertEquals(r[0].deepgramMinutes, r[0].sonioxMinutes)
      assertEquals("0.5", r[1].sonioxMinutes)
    }

  @Test
  fun daysWithoutSonioxShowZero() =
    runTest(dispatcher) {
      counter.recordSonioxSeconds(day2, 60)
      val r = rows()
      assertEquals(7, r.size)
      assertEquals("2025-03-02", r[0].date)
      assertEquals(listOf("0.0"), r.drop(1).map { it.sonioxMinutes }.distinct())
    }

  @Test
  fun emptyCounterShowsSevenZeroRows() =
    runTest(dispatcher) {
      val r = rows()
      assertEquals(7, r.size)
      assertEquals("2025-02-24", r.last().date)
      assertEquals(0, r.sumOf { it.llmCalls + it.offlineCalls })
      assertEquals(listOf("0.0"), r.map { it.sonioxMinutes }.distinct())
    }

  @Test
  fun lastDaysThrowsShowsZeros() =
    runTest(dispatcher) {
      val failing =
        object : UsageCounter {
          override suspend fun usage(now: Instant) = UsageToday(0, 0)

          override suspend fun record(now: Instant) {}

          override suspend fun recordOffline(now: Instant) {}

          override suspend fun recordDeepgramSeconds(now: Instant, seconds: Int) {}

          override suspend fun recordSonioxSeconds(now: Instant, seconds: Int) {}

          override suspend fun lastDays(now: Instant, days: Int): List<DailyUsage> =
            throw IllegalStateException("db")
        }
      val r = rows(failing)
      assertEquals(7, r.size)
      assertEquals("2025-03-02", r[0].date)
      assertEquals(0, r.sumOf { it.llmCalls })
      assertEquals(listOf("0.0"), r.map { it.sonioxMinutes }.distinct())
    }
}
