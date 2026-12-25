package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.fake.FakeAudioSource
import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeechEngine
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.Prompt
import io.github.minhhoang2608.devcaption.domain.PromptCompletionEngine
import io.github.minhhoang2608.devcaption.domain.RateLimiter
import io.github.minhhoang2608.devcaption.domain.RealLiveTranslator
import io.github.minhhoang2608.devcaption.domain.ScriptedOfflineEngine
import io.github.minhhoang2608.devcaption.domain.SlidingWindowRateLimiter
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.virtualClock
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** #715: queue and translator together, with the real limiter and the controller's settings. */
@OptIn(ExperimentalCoroutinesApi::class)
class RealLiveSessionControllerPaidModelTest {
  private val paid = "vendor/paid"
  private val free = "vendor/free:free"

  private class CountingLimiter(private val inner: RateLimiter) : RateLimiter by inner {
    var acquires = 0
    var granted = 0

    override fun tryAcquire(now: Instant): Boolean {
      acquires++
      return inner.tryAcquire(now).also { if (it) granted++ }
    }

    override fun tryAcquire(): Boolean {
      acquires++
      return inner.tryAcquire().also { if (it) granted++ }
    }
  }

  private class Online : PromptCompletionEngine {
    val models = mutableListOf<String>()

    override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
      models += model
      return TranslateResult("xin chào các bạn", TranslationSource.OPENROUTER, model = model)
    }
  }

  private object NoopLauncher : LiveServiceLauncher {
    override fun startService() = Unit

    override fun stopService() = Unit
  }

  private class Rig(
    scope: TestScope,
    val settings: FakeSettingsRepository,
    val availability: FakeModelAvailability = FakeModelAvailability(),
    finals: Int = 60,
  ) {
    val limiter = CountingLimiter(SlidingWindowRateLimiter(18))
    val online = Online()
    val controller: RealLiveSessionController

    init {
      val clock = scope.virtualClock()
      val translator =
        RealLiveTranslator(
          online,
          ScriptedOfflineEngine(),
          settings,
          InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
          FakeGlossaryRepository(),
          FakeUsageCounter(dailyCap = 1000),
          availability,
          clock,
          rateLimiter = limiter,
        )
      controller =
        RealLiveSessionController(
          FakeAudioSource(),
          {
            FakeSpeechEngine(
              List(finals) {
                FakeSpeechEngine.Step(1_000, SpeechEvent.Final("Let us review plan number $it.", 0))
              }
            )
          },
          translator,
          limiter,
          NoopLauncher,
          scope,
          FakeUsageCounter(dailyCap = 1000),
          clock,
          settings,
          { scope.testScheduler.currentTime },
          unavailable = availability.unavailable,
        )
    }
  }

  @Test
  fun paidModelFirstSwitchOffTranslatesEveryFinalWithoutSlots() = runTest {
    val r =
      Rig(this, FakeSettingsRepository(AppSettings(models = listOf(paid), perMinuteLimit = false)))
    r.controller.start()
    advanceTimeBy(61_000)
    runCurrent()
    assertEquals(60, r.online.models.size)
    assertEquals(0, r.limiter.acquires)
    r.controller.stop()
    runCurrent()
  }

  @Test
  fun switchFlippedMidSessionAppliesFromTheNextFinal() = runTest {
    val settings =
      FakeSettingsRepository(AppSettings(models = listOf(paid), perMinuteLimit = false))
    val r = Rig(this, settings)
    r.controller.start()
    advanceTimeBy(10_500)
    runCurrent()
    assertEquals(10, r.online.models.size)
    assertEquals(0, r.limiter.acquires)
    settings.setPerMinuteLimit(true)
    advanceTimeBy(5_000)
    runCurrent()
    assertEquals(true, r.limiter.acquires >= 4)
    r.controller.stop()
    runCurrent()
  }

  @Test
  fun modelOrderChangedMidSessionFollowsTheNewFirstModel() = runTest {
    val settings =
      FakeSettingsRepository(AppSettings(models = listOf(paid, free), perMinuteLimit = false))
    val r = Rig(this, settings)
    r.controller.start()
    advanceTimeBy(5_500)
    runCurrent()
    assertEquals(0, r.limiter.acquires)
    settings.setModels(listOf(free, paid))
    advanceTimeBy(5_000)
    runCurrent()
    assertEquals(true, r.limiter.acquires >= 4)
    r.controller.stop()
    runCurrent()
  }

  @Test
  fun unavailablePaidFirstModelLeavesTheSlotToTheFreePick() = runTest {
    val availability = FakeModelAvailability().also { it.markUnavailable(paid) }
    val settings =
      FakeSettingsRepository(AppSettings(models = listOf(paid, free), perMinuteLimit = false))
    val r = Rig(this, settings, availability)
    r.controller.start()
    advanceTimeBy(30_500)
    runCurrent()
    assertEquals(setOf(free), r.online.models.toSet())
    // Every call on the free model took a slot: never more than the window allows.
    assertEquals(true, r.limiter.granted <= 18)
    assertEquals(true, r.limiter.granted > 0)
    r.controller.stop()
    runCurrent()
  }

  /** Takes every slot of the shared limiter at the session's start. */
  private fun TestScope.fill(r: Rig) {
    val now = virtualClock().instant()
    repeat(18) { r.limiter.tryAcquire(now) }
  }

  @Test
  fun freeFirstPaidSecondSwitchOffFullLimiterTranslatesOnlineWithPaid() = runTest {
    val settings =
      FakeSettingsRepository(AppSettings(models = listOf(free, paid), perMinuteLimit = false))
    val r = Rig(this, settings)
    fill(r)
    r.controller.start()
    advanceTimeBy(30_500)
    runCurrent()
    assertEquals(true, r.online.models.isNotEmpty())
    assertEquals(setOf(paid), r.online.models.toSet())
    assertEquals(18, r.limiter.granted)
    r.controller.stop()
    runCurrent()
  }

  @Test
  fun freeOnlySwitchOffNeverExceeds18FreeCallsPerMinute() = runTest {
    val settings =
      FakeSettingsRepository(AppSettings(models = listOf(free), perMinuteLimit = false))
    val r = Rig(this, settings)
    r.controller.start()
    advanceTimeBy(50_000)
    runCurrent()
    assertEquals(true, r.limiter.granted <= 18)
    assertEquals(true, r.online.models.size <= 18)
    assertEquals(setOf(free), r.online.models.toSet())
    r.controller.stop()
    runCurrent()
  }

  @Test
  fun switchOnFreeFirstPaidSecondFullLimiterStaysOffline() = runTest {
    val settings =
      FakeSettingsRepository(AppSettings(models = listOf(free, paid), perMinuteLimit = true))
    val r = Rig(this, settings)
    fill(r)
    r.controller.start()
    advanceTimeBy(30_500)
    runCurrent()
    assertEquals(0, r.online.models.size)
    assertEquals(18, r.limiter.granted)
    r.controller.stop()
    runCurrent()
  }
}
