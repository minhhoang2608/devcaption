package io.github.minhhoang2608.devcaption.ui.settings

import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.DailyUsage
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.week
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
import org.junit.jupiter.api.Assertions.assertNull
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

  private fun TestScope.state(c: UsageCounter = counter): UsageStatsUiState {
    val vm = UsageStatsViewModel(c, clock, dispatcher)
    advanceUntilIdle()
    assertFalse(vm.state.value.loading)
    return vm.state.value
  }

  @Test
  fun barsShowCallsOnMatchingDays_todayLast() =
    runTest(dispatcher) {
      repeat(3) { counter.record(day1) }
      repeat(2) { counter.record(day2) }
      val s = state()
      assertEquals(
        listOf("24/02", "25/02", "26/02", "27/02", "28/02", "01/03", "02/03"),
        s.bars.map { it.label },
      )
      assertEquals(listOf(0, 0, 0, 0, 0, 3, 2), s.bars.map { it.llmCalls })
      assertEquals(listOf(6), s.bars.indices.filter { s.bars[it].isToday })
      assertEquals("5", s.llmTotal)
    }

  @Test
  fun totalsAreTheCountersNumbers() =
    runTest(dispatcher) {
      repeat(4) { counter.recordOffline(day2) }
      counter.recordOffline(day1)
      repeat(3) { counter.record(day2) }
      counter.recordDeepgramSeconds(day2, 90)
      counter.recordDeepgramSeconds(day1, 600)
      counter.recordSonioxSeconds(day1, 120)
      val s = state()
      val week = counter.week(clock.instant())
      assertEquals(week.days.map { it.llmCalls }, s.bars.map { it.llmCalls })
      assertEquals("${week.llmCalls}", s.llmTotal)
      assertEquals("5", s.offlineCalls)
      assertEquals(11.5, week.deepgramMinutes)
      assertEquals("11,5", s.deepgramMinutes)
      assertEquals("2", s.sonioxMinutes)
      assertEquals(997, week.remainingToday)
      assertEquals("997", s.remainingToday)
    }

  @Test
  fun unusedWeekShowsZerosAndTheWholeCap() =
    runTest(dispatcher) {
      val s = state()
      assertEquals(7, s.bars.size)
      assertEquals(0, s.bars.sumOf { it.llmCalls })
      assertEquals(
        listOf("0", "0", "0", "0", "1.000"),
        listOf(s.llmTotal, s.offlineCalls, s.deepgramMinutes, s.sonioxMinutes, s.remainingToday),
      )
    }

  @Test
  fun minutesUseAVietnameseCommaAndDropAZeroDecimal() {
    assertEquals("0", formatMinutes(0.0))
    assertEquals("0,5", formatMinutes(0.5))
    assertEquals("1,5", formatMinutes(1.5))
    assertEquals("168", formatMinutes(168.0))
    assertEquals("168", formatMinutes(168.04))
    assertEquals("1.234,6", formatMinutes(1234.56))
  }

  @Test
  fun failingCounterShowsEmptyDaysAndNoRemaining() =
    runTest(dispatcher) {
      val failing =
        object : UsageCounter by counter {
          override suspend fun lastDays(now: Instant, days: Int): List<DailyUsage> =
            throw IllegalStateException("db")
        }
      val s = state(failing)
      assertEquals(7, s.bars.size)
      assertEquals(UsageBar("02/03", 0, isToday = true), s.bars.last())
      assertEquals("0", s.llmTotal)
      assertNull(s.remainingToday)
    }
}
