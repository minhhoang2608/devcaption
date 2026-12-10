package io.github.minhhoang2608.devcaption.golden

import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.FallbackTranslateEngine
import io.github.minhhoang2608.devcaption.domain.InvalidKey
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.NoCredit
import io.github.minhhoang2608.devcaption.domain.ProtectedModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.RateLimited
import io.github.minhhoang2608.devcaption.domain.ServerError
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateError
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val SOURCE_TEXT = "run `ls -la` now"

fun fallbackCase(input: JsonObject): JsonObject {
  val models = input.getValue("models").jsonArray.map { it.jsonPrimitive.content }
  val outcomes = input.getValue("outcomes").jsonObject.mapValues { it.value.jsonPrimitive.content }
  fun flag(name: String) = input.getValue(name).jsonPrimitive.boolean
  val calls = mutableListOf<String>()
  val online =
    object : ModelTranslateEngine {
      override suspend fun translate(
        text: String,
        direction: Direction,
        model: String,
      ): TranslateResult {
        calls += model
        return when (val o = outcomes.getValue(model)) {
          "ok" -> TranslateResult("chạy ⟦0⟧ nhé", TranslationSource.OPENROUTER, model = model)
          "bad_placeholders" ->
            TranslateResult("mất rồi", TranslationSource.OPENROUTER, model = model)
          "429" -> throw RateLimited()
          "500" -> throw ServerError(500)
          "402" -> throw NoCredit()
          "401" -> throw InvalidKey()
          "timeout" -> {
            delay(7_000)
            TranslateResult("late", TranslationSource.OPENROUTER, model = model)
          }
          else -> error("unknown outcome $o")
        }
      }
    }
  val offlineReady = flag("offlineModelReady")
  val offline =
    object : TranslateEngine {
      override suspend fun translate(text: String, direction: Direction): TranslateResult {
        if (!offlineReady) throw TranslateError.OfflinePackMissing
        return TranslateResult(text, TranslationSource.MLKIT)
      }
    }
  val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  val usage = FakeUsageCounter(dailyCap = 10)
  if (flag("dailyCapReached")) runBlocking { repeat(10) { usage.record(clock.instant()) } }
  val keys =
    InMemoryKeyStore(if (flag("hasKey")) mapOf(KeyService.OPENROUTER to "k") else emptyMap())
  val settings = AppSettings(models = models, offlineOnly = flag("offlineOnly"))
  val engine =
    FallbackTranslateEngine(
      ProtectedModelTranslateEngine(online),
      offline,
      FakeSettingsRepository(settings),
      keys,
      FakeRateLimiter(allow = !flag("rateLimited")),
      usage,
      clock,
      FakeModelAvailability(),
    )
  var result: TranslateResult? = null
  var error: TranslateError? = null
  runTest {
    try {
      result = engine.translate(SOURCE_TEXT, Direction.EN_VI)
    } catch (e: TranslateError) {
      error = e
    }
  }
  return buildJsonObject {
    val r = result
    if (r == null) {
      put("engine", "error")
    } else {
      put("engine", if (r.source == TranslationSource.OPENROUTER) "llm" else "offline")
      r.model?.let { put("model", it) }
    }
    put("calls", JsonArray(calls.map(::JsonPrimitive)))
    r?.warning?.let { put("warning", it.code) }
    error?.let { put("error", it.code) }
  }
}
