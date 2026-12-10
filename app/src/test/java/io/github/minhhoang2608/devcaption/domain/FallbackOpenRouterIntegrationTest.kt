package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterTranslateEngine
import io.github.minhhoang2608.devcaption.data.openrouter.openRouterClient
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Real [OpenRouterTranslateEngine] over MockWebServer inside the real fallback chain. */
class FallbackOpenRouterIntegrationTest {
  private lateinit var server: MockWebServer
  private val availability = FakeModelAvailability()
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)

  @BeforeEach fun setUp() = run { server = MockWebServer().also { it.start() } }

  @AfterEach fun tearDown() = server.shutdown()

  private fun chain(models: List<String>): FallbackTranslateEngine {
    val settings = FakeSettingsRepository(AppSettings(models = models, offlineOnly = false))
    val keys = InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k"))
    return FallbackTranslateEngine(
      OpenRouterTranslateEngine(openRouterClient(), keys, settings, server.url("/")),
      ScriptedOfflineEngine(),
      settings,
      keys,
      FakeRateLimiter(),
      FakeUsageCounter(dailyCap = 1000),
      clock,
      availability,
    )
  }

  private fun ok(text: String) =
    MockResponse().setBody("""{"choices":[{"message":{"content":"$text"}}]}""")

  private fun modelOf(body: String) =
    Json.parseToJsonElement(body).jsonObject["model"]!!.jsonPrimitive.content

  @Test
  fun removedModelIsMarkedThenNeverRequestedAgain() = runBlocking {
    val engine = chain(listOf("a/a:free", "b/b:free"))
    server.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
    server.enqueue(ok("xin chào"))
    val first = engine.translate("hello", Direction.EN_VI)
    assertEquals("xin chào", first.text)
    assertEquals("b/b:free", first.model)
    assertEquals(setOf("a/a:free"), availability.unavailable.first())
    assertEquals(2, server.requestCount)
    assertEquals("a/a:free", modelOf(server.takeRequest().body.readUtf8()))
    assertEquals("b/b:free", modelOf(server.takeRequest().body.readUtf8()))

    server.enqueue(ok("tạm biệt"))
    engine.translate("bye", Direction.EN_VI)
    assertEquals(3, server.requestCount)
    assertEquals("b/b:free", modelOf(server.takeRequest().body.readUtf8()))
  }
}
