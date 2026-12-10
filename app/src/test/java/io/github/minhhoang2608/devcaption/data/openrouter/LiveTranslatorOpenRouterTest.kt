package io.github.minhhoang2608.devcaption.data.openrouter

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.CaptionBatch
import io.github.minhhoang2608.devcaption.domain.CaptionEngine
import io.github.minhhoang2608.devcaption.domain.CaptionFlushReason
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.LiveContext
import io.github.minhhoang2608.devcaption.domain.LiveSource
import io.github.minhhoang2608.devcaption.domain.RealLiveTranslator
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.time.Clock
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

// Real time (runBlocking): runTest virtual time would fire the 6 s timeout during real I/O.
class LiveTranslatorOpenRouterTest {
  private lateinit var server: MockWebServer

  @BeforeEach fun setUp() = run { server = MockWebServer().also { it.start() } }

  @AfterEach fun tearDown() = server.shutdown()

  private fun ok(content: String) =
    MockResponse()
      .setBody(
        """{"choices":[{"message":{"role":"assistant","content":${Json.encodeToString(String.serializer(), content)}}}]}"""
      )

  private val offline =
    object : TranslateEngine {
      override suspend fun translate(text: String, direction: Direction) =
        TranslateResult("offline:$text", TranslationSource.MLKIT)
    }

  private fun translator(): RealLiveTranslator {
    val settings = FakeSettingsRepository(AppSettings(models = listOf("x/y:free")))
    val keys = InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "sk-or-test-secret"))
    val engine = OpenRouterTranslateEngine(openRouterClient(), keys, settings, server.url("/"))
    return RealLiveTranslator(
      engine,
      offline,
      settings,
      keys,
      FakeGlossaryRepository(),
      FakeUsageCounter(),
      FakeModelAvailability(),
      Clock.systemUTC(),
    )
  }

  private fun batch(vararg s: String) =
    CaptionBatch(0, CaptionFlushReason.Window, 0, s.toList(), CaptionEngine.Llm)

  private fun systemOf(body: String) =
    Json.parseToJsonElement(body)
      .jsonObject["messages"]!!
      .jsonArray[0]
      .jsonObject["content"]!!
      .jsonPrimitive
      .content

  private fun userOf(body: String) =
    Json.parseToJsonElement(body)
      .jsonObject["messages"]!!
      .jsonArray[1]
      .jsonObject["content"]!!
      .jsonPrimitive
      .content

  @Test
  fun secondBatchCarriesFirstBatchAsContext() = runBlocking {
    server.enqueue(ok("xin chào"))
    server.enqueue(ok("tạm biệt"))
    val t = translator()
    val ctx = LiveContext()
    val first = t.translate(batch("hello"), ctx)
    t.translate(batch("bye"), ctx)
    assertEquals(LiveSource.Online, first.source)
    val r1 = server.takeRequest().body.readUtf8()
    val r2 = server.takeRequest().body.readUtf8()
    assertTrue(systemOf(r1).contains("- (chưa có)"))
    assertTrue(systemOf(r2).contains("- hello → xin chào"))
  }

  @Test
  fun threeSentencesMakeExactlyOneRequest() = runBlocking {
    server.enqueue(ok("một\nhai\nba"))
    val r = translator().translate(batch("one", "two", "three"), LiveContext())
    assertEquals(1, server.requestCount)
    assertEquals("one\ntwo\nthree", userOf(server.takeRequest().body.readUtf8()))
    assertEquals(listOf("một", "hai", "ba"), r.sentences.map { it.vietnamese })
  }

  @Test
  fun http429FallsBackOffline() = runBlocking {
    server.enqueue(MockResponse().setResponseCode(429))
    val r = translator().translate(batch("hi"), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals("offline:hi", r.sentences.single().vietnamese)
  }
}
