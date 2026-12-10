package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealLiveSessionControllerSonioxUsageTest {
  private class Script(
    val run: suspend kotlinx.coroutines.flow.FlowCollector<SpeechEvent>.() -> Unit
  ) : SpeechEngine {
    override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> = flow { run() }

    override fun close() = Unit
  }

  private val launcher =
    object : LiveServiceLauncher {
      override fun startService() = Unit

      override fun stopService() = Unit
    }

  private fun TestScope.clockAt(base: Instant): Clock =
    object : Clock() {
      override fun getZone() = ZoneOffset.UTC

      override fun withZone(zone: java.time.ZoneId?) = this

      override fun instant(): Instant = base.plusMillis(testScheduler.currentTime)
    }

  private val hold = { Script { awaitCancellation() } }
  private val start = Instant.parse("2026-01-01T10:00:00Z")

  private fun TestScope.controller(
    usage: FakeUsageCounter,
    source: SpeechSource,
    deepgram: () -> SpeechEngine = hold,
    base: Instant = start,
  ): RealLiveSessionController {
    val settings = FakeSettingsRepository()
    return RealLiveSessionController(
        FakeAudioSource(),
        deepgram,
        FakeLiveTranslator(),
        FakeRateLimiter(),
        launcher,
        backgroundScope,
        usage,
        clockAt(base),
        settings,
        sonioxFactory = hold,
        hasKey = { true },
      )
      .also { c -> kotlinx.coroutines.runBlocking { settings.setSpeechSource(source) } }
  }

  private suspend fun FakeUsageCounter.sums(at: Instant = start): Pair<Int, Int> {
    val days = lastDays(at.plusSeconds(86_400), 3)
    return days.sumOf { it.deepgramSeconds } to days.sumOf { it.sonioxSeconds }
  }

  @Test
  fun sonioxSessionOf90sRecords90SonioxSeconds() = runTest {
    val u = FakeUsageCounter()
    val c = controller(u, SpeechSource.SONIOX)
    c.start()
    advanceTimeBy(90_001)
    runCurrent()
    assertEquals(0 to 60, u.sums())
    c.stop()
    runCurrent()
    assertEquals(0 to 90, u.sums())
  }

  @Test
  fun deepgram30sThenSoniox60sSplitsSeconds() = runTest {
    val u = FakeUsageCounter()
    val dg = {
      Script {
        delay(30_500)
        emit(SpeechEvent.Failed("quota", SpeechFailureKind.QuotaExhausted))
      }
    }
    val c = controller(u, SpeechSource.AUTO, dg)
    c.start()
    advanceTimeBy(90_500)
    c.stop()
    runCurrent()
    assertEquals(30 to 60, u.sums())
  }

  @Test
  fun pausedTimeIsNotCountedOnSoniox() = runTest {
    val u = FakeUsageCounter()
    val c = controller(u, SpeechSource.SONIOX)
    c.start()
    advanceTimeBy(20_001)
    c.pause()
    runCurrent()
    advanceTimeBy(100_000)
    c.resume()
    advanceTimeBy(10_001)
    c.stop()
    runCurrent()
    assertEquals(0 to 30, u.sums())
  }

  @Test
  fun stopWithoutSonioxRecordsNoSonioxSeconds() = runTest {
    val u = FakeUsageCounter()
    val c = controller(u, SpeechSource.AUTO)
    c.start()
    advanceTimeBy(10_001)
    c.stop()
    runCurrent()
    assertEquals(10 to 0, u.sums())

    val u2 = FakeUsageCounter()
    val c2 = controller(u2, SpeechSource.SONIOX)
    c2.start()
    c2.stop()
    runCurrent()
    assertEquals(0 to 0, u2.sums())
    assertEquals(ListenState.Idle, c2.state.value)
  }

  @Test
  fun sonioxSecondsCrossingMidnightSplitByUtcDay() = runTest {
    val base = Instant.parse("2026-12-09T23:59:29Z")
    val u = FakeUsageCounter()
    val c = controller(u, SpeechSource.SONIOX, base = base)
    c.start()
    advanceTimeBy(90_001)
    c.stop()
    runCurrent()
    val days = u.lastDays(base.plusSeconds(86_400), 2)
    assertEquals(listOf(30, 60), days.map { it.sonioxSeconds })
  }
}
