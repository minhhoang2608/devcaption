package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveTranslatorModelHealthTest {
  private class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant = now
  }

  private val clock = MutableClock(Instant.parse("2026-01-01T10:00:00Z"))
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val health = RealModelHealth(clock)
  private val failing = mutableMapOf<String, Exception>()
  private val calls = mutableListOf<String>()

  private val engine =
    object : PromptCompletionEngine {
      override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
        calls += model
        failing[model]?.let { throw it }
        return TranslateResult("xin chào", TranslationSource.OPENROUTER, model = model)
      }
    }

  private fun translator(health: ModelHealth = this.health) =
    RealLiveTranslator(
      engine,
      ScriptedOfflineEngine(),
      FakeSettingsRepository(AppSettings(models = listOf("a", "b"), perMinuteLimit = false)),
      InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "sk-or-test")),
      FakeGlossaryRepository(),
      usage,
      FakeModelAvailability(),
      clock,
      modelHealth = health,
    )

  private suspend fun RealLiveTranslator.run() =
    translate(
      CaptionBatch(0, CaptionFlushReason.Window, 0, listOf("hello"), CaptionEngine.Llm),
      LiveContext(),
    )

  @Test
  fun skippedModelIsNotCalledAndNextModelGoesFirst() = runTest {
    failing["a"] = ServerError(403)
    val t = translator()
    repeat(3) { t.run() }
    assertEquals(listOf("a", "b", "a", "b", "a", "b"), calls)
    calls.clear()
    val calls0 = usage.usage(clock.instant()).calls
    val r = t.run()
    assertEquals(listOf("b"), calls)
    assertEquals(LiveSource.Online, r.source)
    assertEquals(calls0 + 1, usage.usage(clock.instant()).calls)
  }

  @Test
  fun modelTriedAgainAfterTenMinutes() = runTest {
    failing["a"] = ServerError(403)
    val t = translator()
    repeat(3) { t.run() }
    clock.now = clock.now.plusSeconds(600)
    failing.clear()
    calls.clear()
    t.run()
    assertEquals(listOf("a"), calls)
    t.run()
    assertEquals(listOf("a", "a"), calls)
  }

  @Test
  fun serverErrorsDoNotSkipModel() = runTest {
    failing["a"] = ServerError(500)
    val t = translator()
    repeat(3) { t.run() }
    failing["a"] = Timeout()
    repeat(3) { t.run() }
    calls.clear()
    t.run()
    assertEquals("a", calls.first())
  }

  @Test
  fun allModelsSkippedAreStillTried() = runTest {
    failing["a"] = ServerError(403)
    failing["b"] = ServerError(403)
    val t = translator()
    repeat(3) { t.run() }
    assertTrue(health.isSkipped("a") && health.isSkipped("b"))
    failing.remove("b")
    calls.clear()
    val r = t.run()
    assertEquals(listOf("a", "b"), calls)
    assertEquals(LiveSource.Online, r.source)
  }
}
