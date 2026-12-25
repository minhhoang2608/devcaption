package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** #726: the offline card's warning comes from the last attempt of the online chain. */
class LastAttemptPerMinuteLimitTest {
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val paid = "vendor/paid"
  private val paid2 = "vendor/paid2"
  private val free = "vendor/free:free"

  private class Online(
    val fail: Set<String> = emptySet(),
    val chat: Set<String> = emptySet(),
    val hang: Set<String> = emptySet(),
  ) : PromptCompletionEngine {
    val models = mutableListOf<String>()

    override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
      models += model
      if (model in hang) awaitCancellation()
      if (model in fail) throw RateLimited()
      val text =
        if (model in chat) "Dạ, tôi đã sẵn sàng. Bạn có đoạn văn bản cần dịch không?"
        else "xin chào các bạn"
      return TranslateResult(text, TranslationSource.OPENROUTER, model = model)
    }
  }

  private fun translator(
    online: Online,
    limiter: RateLimiter,
    models: List<String>,
    perMinuteLimit: Boolean,
  ) =
    RealLiveTranslator(
      online,
      ScriptedOfflineEngine(),
      FakeSettingsRepository(AppSettings(models = models, perMinuteLimit = perMinuteLimit)),
      InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
      FakeGlossaryRepository(),
      FakeUsageCounter(dailyCap = 1000),
      FakeModelAvailability(),
      clock,
      rateLimiter = limiter,
    )

  private fun batch(slotTaken: Boolean = false) =
    CaptionBatch(
      0,
      CaptionFlushReason.Window,
      0,
      listOf("Can you hear me?"),
      CaptionEngine.Llm,
      slotTaken,
    )

  @Test
  fun paidFailsThenFreeRefusedGivesPerMinuteLimit() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online = Online(fail = setOf(paid))
    val r = translator(online, limiter, listOf(paid, free), false).translate(batch(), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.PerMinuteLimit, r.warning)
    assertEquals(1, limiter.attempts)
  }

  @Test
  fun refusedFirstThenSecondFailsGivesModelError() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online = Online(fail = setOf(paid))
    val r = translator(online, limiter, listOf(free, paid), false).translate(batch(), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.ModelError, r.warning)
  }

  @Test
  fun realModelErrorOnLastAttemptStaysModelError() = runTest {
    val online = Online(fail = setOf(paid, paid2))
    val r =
      translator(online, FakeRateLimiter(allow = false), listOf(paid, paid2), false)
        .translate(batch(), LiveContext())
    assertEquals(LiveWarning.ModelError, r.warning)
  }

  @Test
  fun onlyModelRefusedStillPerMinuteLimit() = runTest {
    val online = Online()
    val r =
      translator(online, FakeRateLimiter(allow = false), listOf(free), false)
        .translate(batch(), LiveContext())
    assertEquals(LiveWarning.PerMinuteLimit, r.warning)
    assertEquals(emptyList<String>(), online.models)
  }

  @Test
  fun chatReplyThenNoSlotGivesPerMinuteLimit() = runTest {
    val limiter = FakeRateLimiter(allow = false)
    val online = Online(chat = setOf(paid))
    val r =
      translator(online, limiter, listOf(paid, paid2), true)
        .translate(batch(slotTaken = true), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.PerMinuteLimit, r.warning)
    assertEquals(listOf(paid), online.models)
  }

  @Test
  fun timeoutOnLastAttemptStaysTimeout() = runTest {
    val limiter = FakeRateLimiter(allow = true)
    val online = Online(fail = setOf(paid), hang = setOf(free))
    val r = translator(online, limiter, listOf(paid, free), false).translate(batch(), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.Timeout, r.warning)
    assertEquals(listOf(paid, free), online.models)
    assertEquals(6_000L, currentTime)
  }
}
