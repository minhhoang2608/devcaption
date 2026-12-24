package io.github.minhhoang2608.devcaption.data.openrouter

import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.fake.RawKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.EmptyResponse
import io.github.minhhoang2608.devcaption.domain.InvalidKey
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ModelNotFound
import io.github.minhhoang2608.devcaption.domain.NoCredit
import io.github.minhhoang2608.devcaption.domain.PromptBuilder
import io.github.minhhoang2608.devcaption.domain.RateLimited
import io.github.minhhoang2608.devcaption.domain.ServerError
import io.github.minhhoang2608.devcaption.domain.Timeout
import io.github.minhhoang2608.devcaption.domain.TranslateException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class OpenRouterTranslateEngineTest {
  private val key = "sk-test-SECRET123456"
  private lateinit var server: MockWebServer
  private lateinit var engine: OpenRouterTranslateEngine

  @BeforeEach
  fun setUp() {
    server = MockWebServer().also { it.start() }
    engine = engineWith(InMemoryKeyStore(mapOf(KeyService.OPENROUTER to key)))
  }

  @AfterEach fun tearDown() = server.shutdown()

  private fun engineWith(keys: KeyStore, client: okhttp3.OkHttpClient = openRouterClient()) =
    OpenRouterTranslateEngine(
      client = client,
      keyStore = keys,
      settings = FakeSettingsRepository(AppSettings(models = listOf("x/y:free"))),
      baseUrl = server.url("/"),
    )

  private fun ok(content: String) =
    MockResponse()
      .setBody(
        """{"choices":[{"message":{"role":"assistant","content":${Json.encodeToString(String.serializer(), content)}}}]}"""
      )

  @Test
  fun returnsContentWithOpenRouterSource() = runTest {
    server.enqueue(ok("  Triển khai thất bại trên staging.\n"))
    val r = engine.translate("Deploy failed on staging.", Direction.EN_VI)
    assertEquals("Triển khai thất bại trên staging.", r.text)
    assertEquals("OpenRouter · free", r.source.label)
  }

  @Test
  fun requestMatchesContract() = runTest {
    server.enqueue(ok("x"))
    engine.translate("Deploy failed.", Direction.EN_VI)
    val req = server.takeRequest()
    assertEquals("/chat/completions", req.path)
    assertEquals("POST", req.method)
    assertEquals("Bearer $key", req.getHeader("Authorization"))
    assertNotNull(req.getHeader("X-Title"))
    val raw = req.body.readUtf8()
    assertFalse(raw.contains(key))
    assertFalse(req.path!!.contains(key))
    val others = req.headers.filter { it.first != "Authorization" }
    assertTrue(others.none { it.second.contains(key) })
    val body = Json.parseToJsonElement(raw).jsonObject
    assertEquals("x/y:free", body["model"]!!.jsonPrimitive.content)
    assertEquals(0.2, body["temperature"]!!.jsonPrimitive.double)
    assertEquals(2048, body["max_tokens"]!!.jsonPrimitive.int)
    assertFalse(body["stream"]!!.jsonPrimitive.boolean)
    val msgs = body["messages"]!!.jsonArray.map { it.jsonObject }
    assertEquals(listOf("system", "user"), msgs.map { it["role"]!!.jsonPrimitive.content })
    val prompt = PromptBuilder.text(Direction.EN_VI, true, emptyList(), "Deploy failed.")
    assertEquals(prompt.system, msgs[0]["content"]!!.jsonPrimitive.content)
    assertEquals("Deploy failed.", msgs[1]["content"]!!.jsonPrimitive.content)
  }

  @Test
  fun perCallModelIsSentAndReturned() = runTest {
    server.enqueue(ok("x"))
    val r = engine.translate("Deploy failed.", Direction.EN_VI, "other/model:free")
    assertEquals("other/model:free", r.model)
    val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertEquals("other/model:free", body["model"]!!.jsonPrimitive.content)
  }

  @Test
  fun reportsPromptTokensWhenTheModelSendsUsage() = runTest {
    val usage =
      """{"choices":[{"message":{"content":"Triển khai lỗi."}}],"usage":{"prompt_tokens":412}}"""
    server.enqueue(MockResponse().setBody(usage))
    assertEquals(412, engine.translate("Deploy failed.", Direction.EN_VI, "m:free").promptTokens)
    server.enqueue(ok("x"))
    assertNull(engine.translate("Deploy failed.", Direction.EN_VI, "m:free").promptTokens)
  }

  @Test
  fun asksTheModelNotToThink() = runTest {
    server.enqueue(ok("x"))
    engine.translate("Deploy failed.", Direction.EN_VI, "m:free")
    val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertEquals("none", body["reasoning"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
  }

  @Test
  fun modelThatMustThinkIsAskedAgainWithoutTheSettingAndRemembered() = runTest {
    val refused =
      """{"error":{"code":400,"message":"Reasoning is mandatory for this endpoint and cannot be disabled."}}"""
    server.enqueue(MockResponse().setResponseCode(400).setBody(refused))
    server.enqueue(ok("Triển khai lỗi."))
    val r = engine.translate("Deploy failed.", Direction.EN_VI, "think/model:free")
    assertEquals("Triển khai lỗi.", r.text)
    assertEquals(2, server.requestCount)
    server.takeRequest()
    val retry = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertNull(retry["reasoning"])
    server.enqueue(ok("x"))
    engine.translate("Deploy failed.", Direction.EN_VI, "think/model:free")
    val next = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertNull(next["reasoning"])
    assertEquals(3, server.requestCount)
    // Other models still get the setting.
    server.enqueue(ok("x"))
    engine.translate("Deploy failed.", Direction.EN_VI, "m:free")
    val other = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertNotNull(other["reasoning"])
  }

  @Test
  fun anOther400IsNotRetried() = runTest {
    val bad = """{"error":{"code":400,"message":"Prompt is too long."}}"""
    server.enqueue(MockResponse().setResponseCode(400).setBody(bad))
    assertThrows<ServerError> { engine.translate("hi", Direction.EN_VI, "m:free") }
    assertEquals(1, server.requestCount)
  }

  @Test
  fun onlyContentIsTheTranslation_andThinkingTokensAreReported() = runTest {
    val reply =
      """{"choices":[{"message":{"content":"Triển khai lỗi.","reasoning":"The user wants Vietnamese."}}],"usage":{"prompt_tokens":300,"completion_tokens_details":{"reasoning_tokens":57}}}"""
    server.enqueue(MockResponse().setBody(reply))
    val r = engine.translate("Deploy failed.", Direction.EN_VI, "m:free")
    assertEquals("Triển khai lỗi.", r.text)
    assertEquals(57, r.reasoningTokens)
    server.enqueue(ok("x"))
    assertNull(engine.translate("Deploy failed.", Direction.EN_VI, "m:free").reasoningTokens)
  }

  @Test
  fun reasoningOnlyReplyWithEmptyContentIsStillAnError() = runTest {
    val reply = """{"choices":[{"message":{"content":"","reasoning":"Thinking..."}}]}"""
    server.enqueue(MockResponse().setBody(reply))
    assertThrows<EmptyResponse> { engine.translate("hi", Direction.EN_VI, "m:free") }
  }

  private val livePrompt = PromptBuilder.text(Direction.EN_VI, true, emptyList(), "Deploy failed.")

  private fun sse(vararg events: String) =
    MockResponse()
      .setHeader("Content-Type", "text/event-stream")
      .setBody(events.joinToString("") { "$it\n\n" })

  private fun chunk(content: String) =
    "data: " +
      """{"choices":[{"delta":{"content":${Json.encodeToString(String.serializer(), content)}}}]}"""

  @Test
  fun streamReportsTheTextSoFarAndReturnsTheWholeReply() = runTest {
    val usage =
      """data: {"choices":[{"delta":{}}],"usage":{"prompt_tokens":300,""" +
        """"completion_tokens_details":{"reasoning_tokens":0}}}"""
    server.enqueue(
      sse(
        ": OPENROUTER PROCESSING",
        chunk("Triển"),
        chunk(" khai"),
        chunk(" lỗi."),
        usage,
        "data: [DONE]",
      )
    )
    val seen = mutableListOf<String>()
    val r = engine.stream(livePrompt, "m:free") { seen += it }
    assertEquals("Triển khai lỗi.", r.text)
    assertEquals("m:free", r.model)
    assertEquals(300, r.promptTokens)
    assertEquals(0, r.reasoningTokens)
    assertEquals("Triển khai lỗi.", seen.last())
    assertTrue(seen.zipWithNext().all { (a, b) -> b.startsWith(a) })
    val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertTrue(body["stream"]!!.jsonPrimitive.boolean)
    assertEquals("none", body["reasoning"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
  }

  @Test
  fun streamIgnoresThinkingTextInTheDeltas() = runTest {
    val thinking = """data: {"choices":[{"delta":{"reasoning":"Translate it."}}]}"""
    server.enqueue(sse(thinking, chunk("Xong."), "data: [DONE]"))
    val seen = mutableListOf<String>()
    assertEquals("Xong.", engine.stream(livePrompt, "m:free") { seen += it }.text)
    assertEquals(listOf("Xong."), seen.distinct())
  }

  @Test
  fun streamErrorPartWayThroughIsAServerError() = runTest {
    val error = """data: {"error":{"code":502,"message":"Provider disconnected"}}"""
    server.enqueue(sse(chunk("Triển"), error))
    assertThrows<ServerError> { engine.stream(livePrompt, "m:free") {} }
  }

  @Test
  fun streamWithNoTextIsAnEmptyResponse() = runTest {
    server.enqueue(sse("data: [DONE]"))
    assertThrows<EmptyResponse> { engine.stream(livePrompt, "m:free") {} }
  }

  @Test
  fun streamTakesAWholeJsonReplyFromAServerThatDoesNotStream() = runTest {
    server.enqueue(
      MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody("""{"choices":[{"message":{"role":"assistant","content":"Xong."}}]}""")
    )
    assertEquals("Xong.", engine.stream(livePrompt, "m:free") {}.text)
  }

  @Test
  fun streamHttpErrorsMapLikeTheNonStreamedCall() = runTest {
    server.enqueue(MockResponse().setResponseCode(429))
    assertThrows<RateLimited> { engine.stream(livePrompt, "m:free") {} }
    server.enqueue(MockResponse().setResponseCode(401))
    assertThrows<InvalidKey> { engine.stream(livePrompt, "m:free") {} }
  }

  @Test
  fun streamRetriesWithoutTheThinkingSettingWhenTheModelMustThink() = runTest {
    val refused = """{"error":{"code":400,"message":"Reasoning is mandatory for this endpoint."}}"""
    server.enqueue(MockResponse().setResponseCode(400).setBody(refused))
    server.enqueue(sse(chunk("Được."), "data: [DONE]"))
    assertEquals("Được.", engine.stream(livePrompt, "think/model:free") {}.text)
    server.takeRequest()
    val retry = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertNull(retry["reasoning"])
    assertTrue(retry["stream"]!!.jsonPrimitive.boolean)
  }

  private fun assertFails(response: MockResponse, check: (TranslateException) -> Unit) = runTest {
    server.enqueue(response)
    val e = assertThrows<TranslateException> { engine.translate("hi", Direction.EN_VI) }
    check(e)
    for (s in listOf(e.message.orEmpty(), e.toString(), e.stackTraceToString())) {
      assertFalse(s.contains(key))
    }
    assertFalse(engine.toString().contains(key))
  }

  @Test
  fun mapsStatusCodes() {
    assertFails(MockResponse().setResponseCode(429)) { assertTrue(it is RateLimited) }
    assertFails(MockResponse().setResponseCode(402)) { assertTrue(it is NoCredit) }
    assertFails(MockResponse().setResponseCode(401).setBody("bad $key")) {
      assertTrue(it is InvalidKey)
    }
    assertFails(MockResponse().setResponseCode(500)) { assertEquals(500, (it as ServerError).code) }
    assertFails(MockResponse().setResponseCode(503)) { assertEquals(503, (it as ServerError).code) }
    // OkHttp retries a 408 once, so queue a second one.
    server.enqueue(MockResponse().setResponseCode(408))
    assertFails(MockResponse().setResponseCode(408)) { assertTrue(it is ServerError) }
  }

  @Test
  fun mapsEmptyResponses() {
    assertFails(MockResponse().setBody("""{"choices":[]}""")) { assertTrue(it is EmptyResponse) }
    assertFails(ok("")) { assertTrue(it is EmptyResponse) }
    assertFails(ok("   ")) { assertTrue(it is EmptyResponse) }
    assertFails(MockResponse().setBody("""{"choices":[{"message":{"content":null}}]}""")) {
      assertTrue(it is EmptyResponse)
    }
    assertFails(MockResponse().setBody("not json")) { assertTrue(it is EmptyResponse) }
  }

  @Test
  fun slowResponseTimesOut() = runTest {
    val fast = openRouterClient().newBuilder().callTimeout(300, TimeUnit.MILLISECONDS).build()
    val e = engineWith(InMemoryKeyStore(mapOf(KeyService.OPENROUTER to key)), fast)
    server.enqueue(ok("late").setHeadersDelay(5, TimeUnit.SECONDS))
    assertThrows<Timeout> { e.translate("hi", Direction.EN_VI) }
  }

  @Test
  fun defaultClientHasSixSecondCallTimeout() {
    assertEquals(6000, openRouterClient().callTimeoutMillis)
  }

  @Test
  fun missingKeyThrowsInvalidKeyWithoutRequest() = runTest {
    for (keys in
      listOf(InMemoryKeyStore(), InMemoryKeyStore(mapOf(KeyService.OPENROUTER to " ")))) {
      assertThrows<InvalidKey> { engineWith(keys).translate("hi", Direction.EN_VI) }
    }
    assertEquals(0, server.requestCount)
  }

  private fun failWith(code: Int, body: String): Throwable {
    server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    return assertThrows<TranslateException> {
      kotlinx.coroutines.runBlocking { engine.translate("hi", Direction.EN_VI) }
    }
  }

  @Test
  fun status404IsModelNotFound() {
    assertTrue(failWith(404, "{}") is ModelNotFound)
  }

  @Test
  fun status400InvalidModelIsModelNotFound() {
    val e = failWith(400, """{"error":{"message":"x/y is not a valid model ID"}}""")
    assertTrue(e is ModelNotFound)
    assertFalse(e.toString().contains("valid model"))
  }

  @Test
  fun status400ModelVariantsAreModelNotFound() {
    for (msg in
      listOf(
        "No endpoints found for model x/y:free",
        "Invalid model: x/y",
        "Model x/y does not exist",
        "x/y is not a valid model ID",
      )) {
      assertTrue(failWith(400, """{"error":{"message":"$msg"}}""") is ModelNotFound, msg)
    }
  }

  @Test
  fun otherStatus400IsServerError() {
    for (body in
      listOf(
        """{"error":{"message":"Invalid JSON in request"}}""",
        """{"error":{"message":"max_tokens too large"}}""",
        """{"error":{"message":"Invalid value for model parameter temperature"}}""",
        "plain text",
      )) {
      val e = failWith(400, body)
      assertTrue(e is ServerError)
      assertEquals(400, (e as ServerError).code)
    }
  }

  @ParameterizedTest
  @ValueSource(strings = ["sk-\u200Bsecret", "sk-secret\n", "sk-sec\u0001ret"])
  fun badHeaderKeyIsInvalidKeyWithoutRequestOrLeak(bad: String) = runTest {
    val raw = engineWith(RawKeyStore(mapOf(KeyService.OPENROUTER to bad)))
    val prompt = PromptBuilder.text(Direction.EN_VI, true, emptyList(), "Deploy failed.")
    val t = assertThrows<InvalidKey> { raw.translate("Deploy failed.", Direction.EN_VI) }
    val s = assertThrows<InvalidKey> { raw.stream(prompt, "m:free") {} }
    assertFalse((t.message.orEmpty() + s.message.orEmpty()).contains("secret"))
    assertEquals(0, server.requestCount)
  }
}
