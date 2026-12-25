package io.github.minhhoang2608.devcaption.data.openrouter

import io.github.minhhoang2608.devcaption.data.fake.FakeLoadedImage
import io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.fake.RawKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.ModelCatalog
import io.github.minhhoang2608.devcaption.domain.VisionModelCooldown
import io.github.minhhoang2608.devcaption.domain.image.LayoutAttempt
import io.github.minhhoang2608.devcaption.domain.image.LayoutFailure
import io.github.minhhoang2608.devcaption.domain.image.LayoutResult
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class OpenRouterLayoutAnalyzerTest {
  private val key = "sk-test-SECRET123456"
  private val jpeg = byteArrayOf(1, 2, 3, 4, 5)
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val lines =
    listOf(
      RecognizedLine(1, "foo", TextBox(0, 0, 10, 10)),
      RecognizedLine(2, "bar", TextBox(0, 10, 10, 20)),
    )
  private val image = FakeLoadedImage(100, 100)
  private val canceled = AtomicInteger()
  private val limiter = FakeRateLimiter()
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private var keys: KeyStore = InMemoryKeyStore(mapOf(KeyService.OPENROUTER to key))
  private var settings = AppSettings(visionModels = listOf("main/m:free", "backup/b:free"))
  private var catalog: ModelCatalog =
    FakeModelCatalog(visionModels = listOf("main/m:free", "backup/b:free", "cat/c:free"))
  private lateinit var server: MockWebServer

  @BeforeEach fun setUp() = run { server = MockWebServer().also { it.start() } }

  @AfterEach fun tearDown() = server.shutdown()

  private fun analyzer(
    timeout: Long = 20_000,
    cooldown: VisionModelCooldown = VisionModelCooldown(clock),
  ): OpenRouterLayoutAnalyzer {
    val client =
      OkHttpClient.Builder()
        .eventListener(
          object : EventListener() {
            override fun canceled(call: Call) {
              canceled.incrementAndGet()
            }
          }
        )
        .build()
    return OpenRouterLayoutAnalyzer(
      client,
      keys,
      FakeSettingsRepository(settings),
      limiter,
      usage,
      catalog,
      clock,
      cooldown,
      encoder = { jpeg },
      baseUrl = server.url("/"),
      timeoutMillis = timeout,
    )
  }

  private val valid = """{"blocks":[{"type":"paragraph","lines":[1,2]}]}"""

  private fun ok(content: String = valid) =
    MockResponse().setBody("""{"choices":[{"message":{"content":${JsonPrimitive(content)}}}]}""")

  private suspend fun analyzeReal(a: OpenRouterLayoutAnalyzer) =
    withContext(Dispatchers.Default) { a.analyze(image, lines) }

  private suspend fun calls() = usage.usage(clock.instant()).calls

  @Test
  fun requestBodyShape() = runTest {
    server.enqueue(ok("```json\n$valid\n```"))
    val r = analyzeReal(analyzer())
    assertEquals(LayoutResult.Reply("```json\n$valid\n```"), r)
    val req = server.takeRequest()
    assertEquals("/chat/completions", req.path)
    assertEquals("Bearer $key", req.getHeader("Authorization"))
    val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
    assertEquals("main/m:free", body["model"]!!.jsonPrimitive.content)
    assertEquals(0.0, body["temperature"]!!.jsonPrimitive.content.toDouble(), 0.0)
    assertFalse("structured_outputs" in body)
    assertFalse("response_format" in body)
    val messages = body["messages"]!!.jsonArray
    assertEquals(
      OpenRouterLayoutAnalyzer.SYSTEM_PROMPT,
      messages[0].jsonObject["content"]!!.jsonPrimitive.content,
    )
    val content = messages[1].jsonObject["content"]!!.jsonArray
    assertEquals("text", content[0].jsonObject["type"]!!.jsonPrimitive.content)
    assertEquals("[1] foo\n[2] bar", content[0].jsonObject["text"]!!.jsonPrimitive.content)
    assertEquals("image_url", content[1].jsonObject["type"]!!.jsonPrimitive.content)
    val url = content[1].jsonObject["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content
    val prefix = "data:image/jpeg;base64,"
    assertTrue(url.startsWith(prefix))
    assertEquals(jpeg.toList(), Base64.getDecoder().decode(url.removePrefix(prefix)).toList())
  }

  @Test
  fun systemPromptMatchesDocs() {
    val doc = java.io.File("../docs/tech-stack.md").readText()
    assertTrue(doc.contains(OpenRouterLayoutAnalyzer.SYSTEM_PROMPT))
  }

  @Test
  fun mainFailsBackupSucceeds() = runTest {
    server.enqueue(MockResponse().setResponseCode(500))
    server.enqueue(ok())
    val r = analyzeReal(analyzer()) as LayoutResult.Reply
    assertEquals(valid, r.json)
    assertEquals(listOf(LayoutAttempt("main/m:free", LayoutFailure.NETWORK, 500)), r.attempts)
    assertEquals(2, server.requestCount)
    server.takeRequest()
    val second = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
    assertEquals("backup/b:free", second["model"]!!.jsonPrimitive.content)
  }

  @Test
  fun allFailIsUnavailableAfterThreeCalls() = runTest {
    server.enqueue(MockResponse().setResponseCode(500))
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(MockResponse().setResponseCode(500))
    assertEquals(LayoutFailure.NETWORK, (analyzeReal(analyzer()) as LayoutResult.Failed).reason)
    assertEquals(3, server.requestCount)
  }

  @Test
  fun busyModelsThenCatalogueGiveReplyOnThirdCall() = runTest {
    server.enqueue(MockResponse().setResponseCode(429))
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(ok())
    val r = analyzeReal(analyzer()) as LayoutResult.Reply
    assertEquals(3, server.requestCount)
    assertEquals(3, limiter.attempts)
    assertEquals(listOf("main/m:free", "backup/b:free", "cat/c:free"), List(3) { modelOf() })
    assertEquals(2, r.attempts.size)
  }

  @Test
  fun longListStillMakesAtMostThreeCalls() = runTest {
    settings = AppSettings(visionModels = listOf("m1:free", "m2:free", "m3:free", "m4:free"))
    repeat(4) { server.enqueue(MockResponse().setResponseCode(429)) }
    val r = analyzeReal(analyzer()) as LayoutResult.Failed
    assertEquals(LayoutFailure.RATE_LIMITED, r.reason)
    assertEquals(3, server.requestCount)
    assertEquals(listOf("m1:free", "m2:free", "m3:free"), List(3) { modelOf() })
  }

  @Test
  fun networkDropThenCatalogueGivesReply() = runTest {
    settings = AppSettings(visionModels = listOf("main/m:free"))
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
    server.enqueue(ok())
    analyzeReal(analyzer())
    assertEquals(2, server.requestCount)
  }

  @Test
  fun emptyReplyDoesNotUseTheCatalogue() = runTest {
    server.enqueue(MockResponse().setBody("""{"choices":[]}"""))
    server.enqueue(MockResponse().setBody("""{"choices":[]}"""))
    val r = analyzeReal(analyzer()) as LayoutResult.Failed
    assertEquals(LayoutFailure.EMPTY_REPLY, r.reason)
    assertEquals(2, server.requestCount)
  }

  @Test
  fun busyModelGoesLastForFiveMinutes() = runTest {
    val cooldown = VisionModelCooldown(clock)
    server.enqueue(MockResponse().setResponseCode(429))
    server.enqueue(ok())
    analyzeReal(analyzer(cooldown = cooldown))
    assertEquals(listOf("main/m:free", "backup/b:free"), List(2) { modelOf() })
    // Picture 2 starts with the backup.
    server.enqueue(ok())
    analyzeReal(analyzer(cooldown = cooldown))
    assertEquals("backup/b:free", modelOf())
  }

  @Test
  fun oneModelThenCatalogueMakesTwoCalls() = runTest {
    settings = AppSettings(visionModels = listOf("main/m:free"))
    catalog = FakeModelCatalog(visionModels = listOf("main/m:free", "cat/c:free"))
    server.enqueue(MockResponse().setResponseCode(500))
    server.enqueue(MockResponse().setResponseCode(500))
    assertEquals(LayoutFailure.NETWORK, (analyzeReal(analyzer()) as LayoutResult.Failed).reason)
    assertEquals(2, server.requestCount)
  }

  @Test
  fun rateLimitedTwiceIsRateLimited() = runTest {
    repeat(3) { server.enqueue(MockResponse().setResponseCode(429)) }
    assertEquals(
      LayoutFailure.RATE_LIMITED,
      (analyzeReal(analyzer()) as LayoutResult.Failed).reason,
    )
    assertEquals(3, server.requestCount)
  }

  @Test
  fun unauthorizedDoesNotTryBackup() = runTest {
    server.enqueue(MockResponse().setResponseCode(401))
    assertEquals(LayoutFailure.OTHER, (analyzeReal(analyzer()) as LayoutResult.Failed).reason)
    assertEquals(1, server.requestCount)
  }

  @Test
  fun emptyAnswerTriesBackup() = runTest {
    server.enqueue(MockResponse().setBody("""{"choices":[]}"""))
    server.enqueue(ok())
    val r = analyzeReal(analyzer()) as LayoutResult.Reply
    assertEquals(listOf(LayoutAttempt("main/m:free", LayoutFailure.EMPTY_REPLY, 200)), r.attempts)
  }

  @Test
  fun rejectedReplyTriesBackupAndKeepsReason() = runTest {
    server.enqueue(ok("""{"blocks":[]}"""))
    server.enqueue(ok())
    val r = analyzeReal(analyzer()) as LayoutResult.Reply
    assertEquals(2, server.requestCount)
    assertEquals(listOf(LayoutAttempt("main/m:free", LayoutFailure.INVALID_REPLY, 200)), r.attempts)
  }

  @Test
  fun failedAttemptsNameModelAndStatus() = runTest {
    server.enqueue(MockResponse().setResponseCode(429))
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(MockResponse().setResponseCode(500))
    val r = analyzeReal(analyzer()) as LayoutResult.Failed
    assertEquals(
      listOf(
        "layout_failed model=main/m:free reason=RATE_LIMITED http=429",
        "layout_failed model=backup/b:free reason=NETWORK http=503",
        "layout_failed model=cat/c:free reason=NETWORK http=500",
      ),
      r.attempts.map { it.line() },
    )
  }

  private fun modelOf(): String =
    Json.parseToJsonElement(server.takeRequest().body.readUtf8())
      .jsonObject["model"]!!
      .jsonPrimitive
      .content

  @Test
  fun main429Backup200GivesReply() = runTest {
    server.enqueue(MockResponse().setResponseCode(429))
    server.enqueue(ok())
    val r = analyzeReal(analyzer()) as LayoutResult.Reply
    assertEquals(listOf(LayoutAttempt("main/m:free", LayoutFailure.RATE_LIMITED, 429)), r.attempts)
  }

  @Test
  fun main429Backup404CatalogueGivesReply() = runTest {
    server.enqueue(MockResponse().setResponseCode(429))
    server.enqueue(MockResponse().setResponseCode(404))
    server.enqueue(ok())
    val r = analyzeReal(analyzer()) as LayoutResult.Reply
    assertEquals(3, server.requestCount)
    assertEquals(
      listOf(
        LayoutAttempt("main/m:free", LayoutFailure.RATE_LIMITED, 429),
        LayoutAttempt("backup/b:free", LayoutFailure.MODEL_NOT_FOUND, 404),
      ),
      r.attempts,
    )
    assertEquals("main/m:free", modelOf())
    assertEquals("backup/b:free", modelOf())
    assertEquals("cat/c:free", modelOf())
    assertEquals(3, calls())
    assertEquals(3, limiter.attempts)
  }

  @Test
  fun allFailListsEveryReason() = runTest {
    server.enqueue(MockResponse().setResponseCode(429))
    server.enqueue(MockResponse().setResponseCode(404))
    server.enqueue(MockResponse().setResponseCode(500))
    val r = analyzeReal(analyzer()) as LayoutResult.Failed
    assertEquals(
      listOf(
        "layout_failed model=main/m:free reason=RATE_LIMITED http=429",
        "layout_failed model=backup/b:free reason=MODEL_NOT_FOUND http=404",
        "layout_failed model=cat/c:free reason=NETWORK http=500",
      ),
      r.attempts.map { it.line() },
    )
  }

  @Test
  fun notFoundRetriesOnlyOnce() = runTest {
    catalog = FakeModelCatalog(visionModels = listOf("cat/c:free", "cat/d:free"))
    repeat(3) { server.enqueue(MockResponse().setResponseCode(404)) }
    analyzeReal(analyzer())
    assertEquals(3, server.requestCount)
  }

  @Test
  fun busyModelsOpenTheCatalogue() = runTest {
    var asked = false
    catalog =
      object : ModelCatalog {
        override suspend fun freeModels() = emptyList<String>()

        override suspend fun freeVisionModels(): List<String> {
          asked = true
          return listOf("cat/c:free")
        }

        override suspend fun allModelIds(): Set<String>? = null
      }
    server.enqueue(MockResponse().setResponseCode(429))
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(ok())
    analyzeReal(analyzer())
    assertEquals(3, server.requestCount)
    assertTrue(asked)
  }

  @Test
  fun catalogueSkipsTriedModelsAndEmptyCatalogueStops() = runTest {
    catalog = FakeModelCatalog(visionModels = listOf("main/m:free", "backup/b:free"))
    server.enqueue(MockResponse().setResponseCode(404))
    server.enqueue(MockResponse().setResponseCode(404))
    val r = analyzeReal(analyzer()) as LayoutResult.Failed
    assertEquals(2, server.requestCount)
    assertEquals(LayoutFailure.MODEL_NOT_FOUND, r.reason)
  }

  @Test
  fun limiterDeniedBeforeCatalogueCallMakesNoRequest() = runTest {
    server.enqueue(MockResponse().setResponseCode(404))
    server.enqueue(MockResponse().setResponseCode(404))
    // Allow two calls, then deny the third.
    val denying =
      object : io.github.minhhoang2608.devcaption.domain.RateLimiter by limiter {
        var n = 0

        override fun tryAcquire(now: Instant) = ++n <= 2
      }
    val r =
      OpenRouterLayoutAnalyzer(
        OkHttpClient(),
        keys,
        FakeSettingsRepository(settings),
        denying,
        usage,
        catalog,
        clock,
        encoder = { jpeg },
        baseUrl = server.url("/"),
      )
    val res = withContext(Dispatchers.Default) { r.analyze(image, lines) } as LayoutResult.Failed
    assertEquals(LayoutFailure.RATE_LIMITED, res.reason)
    assertEquals(2, server.requestCount)
  }

  @Test
  fun dropHasNoStatusAndTimeoutNamesModel() = runTest {
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
    settings = AppSettings(visionModels = listOf("main/m:free"))
    catalog = FakeModelCatalog(visionModels = emptyList())
    val r = analyzeReal(analyzer()) as LayoutResult.Failed
    assertEquals(listOf(LayoutAttempt("main/m:free", LayoutFailure.NETWORK, null)), r.attempts)
  }

  @Test
  fun connectionDropIsNetwork() = runTest {
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
    assertEquals(LayoutFailure.NETWORK, (analyzeReal(analyzer()) as LayoutResult.Failed).reason)
  }

  @Test
  fun slowerThan20sIsTimeoutAndCancelled() = runTest {
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
    val r = analyzer().analyze(image, lines)
    assertEquals(LayoutFailure.TIMEOUT, (r as LayoutResult.Failed).reason)
    assertEquals("main/m:free", r.attempts.single().model)
    assertEquals(20_000, testScheduler.currentTime)
    // The call is cancelled at once, so the server may never see it.
    val deadline = System.nanoTime() + 5_000_000_000L
    while (canceled.get() == 0 && System.nanoTime() < deadline) Thread.sleep(10)
    assertTrue(canceled.get() >= 1)
  }

  @Test
  fun eachCallAcquiresLimiterAndCountsOnce() = runTest {
    server.enqueue(MockResponse().setResponseCode(500))
    server.enqueue(ok())
    analyzeReal(analyzer())
    assertEquals(2, limiter.attempts)
    assertEquals(2, calls())
  }

  @Test
  fun deniedLimiterMakesNoRequest() = runTest {
    limiter.allow = false
    assertEquals(
      LayoutFailure.RATE_LIMITED,
      (analyzeReal(analyzer()) as LayoutResult.Failed).reason,
    )
    assertEquals(0, server.requestCount)
    assertEquals(0, calls())
  }

  @Test
  fun dailyCapReachedMakesNoRequest() = runTest {
    usage.dailyCap = 0
    assertEquals(
      LayoutFailure.RATE_LIMITED,
      (analyzeReal(analyzer()) as LayoutResult.Failed).reason,
    )
    assertEquals(0, server.requestCount)
  }

  @Test
  fun missingKeyMakesNoRequestAndNoUsage() = runTest {
    keys = InMemoryKeyStore()
    assertTrue(analyzeReal(analyzer()) is LayoutResult.Failed)
    assertEquals(0, server.requestCount)
    assertEquals(0, calls())
    assertEquals(0, limiter.attempts)
  }

  @Test
  fun failureAndSourceNeverContainKeyOrImage() = runTest {
    server.enqueue(MockResponse().setResponseCode(500).setBody(key))
    server.enqueue(MockResponse().setResponseCode(500).setBody(key))
    val r = analyzeReal(analyzer())
    assertFalse(r.toString().contains(key))
    val banned = Regex("""\bLog\.|println\(|Timber""")
    listOf("OpenRouterLayoutAnalyzer.kt", "VisionImageEncoder.kt").forEach {
      val text =
        java.io
          .File("src/main/java/io/github/minhhoang2608/devcaption/data/openrouter/$it")
          .readText()
      assertFalse(banned.containsMatchIn(text), it)
    }
  }

  @Test
  fun badHeaderKeyFailsAsOtherWithoutRequestOrLeak() = runTest {
    keys = RawKeyStore(mapOf(KeyService.OPENROUTER to "sk-\u200Bsecret"))
    val r = analyzeReal(analyzer())
    assertEquals(LayoutFailure.OTHER, (r as LayoutResult.Failed).reason)
    assertFalse(r.toString().contains("secret"))
    assertEquals(0, server.requestCount)
  }

  @Test
  fun paidVisionModelSwitchOffIgnoresFullLimiter() = runTest {
    settings = AppSettings(visionModels = listOf("v/paid"), perMinuteLimit = false)
    limiter.allow = false
    server.enqueue(ok())
    assertTrue(analyzeReal(analyzer()) is LayoutResult.Reply)
    assertEquals(1, server.requestCount)
    assertEquals(0, limiter.attempts)
    assertEquals(1, calls())
  }

  @Test
  fun freeRefusedThenPaidAnswersSwitchOff() = runTest {
    settings = AppSettings(visionModels = listOf("v/f:free", "v/paid"), perMinuteLimit = false)
    limiter.allow = false
    server.enqueue(ok())
    val r = analyzeReal(analyzer())
    assertTrue(r is LayoutResult.Reply)
    assertEquals(1, server.requestCount)
    assertEquals(1, limiter.attempts)
    assertEquals(
      listOf(LayoutAttempt("v/f:free", LayoutFailure.RATE_LIMITED)),
      (r as LayoutResult.Reply).attempts,
    )
  }

  @Test
  fun freeVisionModelSwitchOffFullLimiterRateLimited() = runTest {
    settings = AppSettings(visionModels = listOf("v/f:free"), perMinuteLimit = false)
    limiter.allow = false
    val r = analyzeReal(analyzer())
    assertEquals(0, server.requestCount)
    assertEquals(LayoutFailure.RATE_LIMITED, (r as LayoutResult.Failed).reason)
  }

  @Test
  fun switchOnPaidModelFullLimiterRateLimited() = runTest {
    settings = AppSettings(visionModels = listOf("v/paid"), perMinuteLimit = true)
    limiter.allow = false
    val r = analyzeReal(analyzer())
    assertEquals(0, server.requestCount)
    assertEquals(LayoutFailure.RATE_LIMITED, (r as LayoutResult.Failed).reason)
  }

  @Test
  fun dailyCapStopsPaidVisionModel() = runTest {
    settings = AppSettings(visionModels = listOf("v/paid"), perMinuteLimit = false)
    val capped = FakeUsageCounter(dailyCap = 0)
    val a =
      OpenRouterLayoutAnalyzer(
        OkHttpClient(),
        keys,
        FakeSettingsRepository(settings),
        limiter,
        capped,
        catalog,
        clock,
        encoder = { jpeg },
        baseUrl = server.url("/"),
      )
    val r = analyzeReal(a)
    assertEquals(0, server.requestCount)
    assertEquals(LayoutFailure.RATE_LIMITED, (r as LayoutResult.Failed).reason)
  }
}
