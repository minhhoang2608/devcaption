package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeLoadedImage
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.fake.LayoutFixtures
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterLayoutAnalyzer
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.FallbackTranslateEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ProtectedModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ProtectedTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ScriptedOfflineEngine
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImageTranslatorLayoutTest {
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val limiter = FakeRateLimiter()
  private val ref = ImageRef("content://img/1")
  private val allowed =
    AppSettings(
      models = listOf("a"),
      offlineOnly = false,
      visionAiConsent = VisionAiConsent.ALLOWED,
      visionModel = "main/m:free",
      visionBackupModel = "backup/b:free",
    )

  private class Source : ImageSource {
    override suspend fun open(ref: ImageRef): LoadedImage = FakeLoadedImage(100, 100)
  }

  private class Recognizer(val lines: List<RecognizedLine>) : TextRecognizer {
    override suspend fun recognize(image: LoadedImage) = lines
  }

  private class Echo : ModelTranslateEngine {
    override suspend fun translate(text: String, direction: Direction, model: String) =
      TranslateResult(
        text.split("\n\n").joinToString("\n\n") { if (it.startsWith("⟦")) it else "vi:$it" },
        TranslationSource.OPENROUTER,
        model = model,
      )
  }

  private class Scripted(val result: suspend () -> LayoutResult) : LayoutAnalyzer {
    var calls = 0

    override suspend fun analyze(image: LoadedImage, lines: List<RecognizedLine>): LayoutResult {
      calls++
      return result()
    }
  }

  private fun chain(s: AppSettings) =
    FallbackTranslateEngine(
      ProtectedModelTranslateEngine(Echo()),
      BlockwiseOfflineEngine(ProtectedTranslateEngine(ScriptedOfflineEngine())),
      FakeSettingsRepository(s),
      InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
      limiter,
      usage,
      clock,
      FakeModelAvailability(),
    )

  private fun translator(
    analyzer: LayoutAnalyzer,
    s: AppSettings = allowed,
    lines: List<RecognizedLine> = LayoutFixtures.CHAT_LINES,
    log: LayoutLog = NoLayoutLog,
  ) =
    ImageTranslatorImpl(
      Source(),
      Recognizer(lines),
      chain(s),
      FakeHistoryRepository(),
      clock,
      FakeSettingsRepository(s),
      analyzer,
      log,
    )

  private fun done(p: List<ImageProgress>) = (p.last() as ImageProgress.Done).result

  private suspend fun run(t: ImageTranslatorImpl, d: Direction? = null) =
    t.translate(ref, d).toList()

  @Test
  fun consentAllowedUsesAiLayoutAndEmitsLayouting() = runTest {
    val a = Scripted { LayoutResult.Reply(LayoutFixtures.CHAT_REPLY) }
    val p = run(translator(a))
    assertEquals(
      listOf(ImageProgress.Reading, ImageProgress.Layouting, ImageProgress.Translating),
      p.dropLast(1),
    )
    val r = done(p)
    assertEquals(LayoutKind.AI, r.layoutKind)
    assertTrue(r.blocks.any { it.type == BlockType.MESSAGE })
    assertTrue(r.blocks.all { it.translation != null })
  }

  private fun chatLines() =
    listOf(
      RecognizedLine(0, "Lan 10:02 AM", TextBox(10, 100, 310, 120)),
      RecognizedLine(0, "Hi team", TextBox(10, 124, 310, 144)),
      RecognizedLine(0, "Minh 10:05 AM", TextBox(10, 200, 310, 220)),
      RecognizedLine(0, "Run npm run build now", TextBox(10, 224, 310, 244)),
    )

  @Test
  fun aiOffChat_usesSimpleMessagesWithoutAnalyzerCall() = runTest {
    val s = allowed.copy(visionAiConsent = VisionAiConsent.DENIED)
    val history = FakeHistoryRepository()
    val t =
      ImageTranslatorImpl(
        Source(),
        Recognizer(chatLines()),
        chain(s),
        history,
        clock,
        FakeSettingsRepository(s),
        ThrowingLayoutAnalyzer,
      )
    val r = done(run(t))
    assertEquals(LayoutKind.SIMPLE, r.layoutKind)
    assertEquals(listOf("Lan", "Minh"), r.blocks.map { it.message?.sender })
    assertTrue(r.blocks.all { it.type == BlockType.MESSAGE && it.translation != null })
    assertTrue(r.blocks[1].translation!!.contains("npm run build"))
    assertEquals(r.copyText(), history.observe("", false).first().first().result)
    assertTrue(r.copyText().startsWith("Lan: "))
  }

  @Test
  fun noUploadSkipsAnalyzer() = runTest {
    val cases =
      listOf(
        allowed.copy(visionAiConsent = VisionAiConsent.DENIED),
        allowed.copy(visionAiConsent = VisionAiConsent.UNSET),
        allowed.copy(offlineOnly = true),
        allowed.copy(textEngine = TextEngine.MLKIT),
      )
    for (s in cases) {
      val p = run(translator(ThrowingLayoutAnalyzer, s))
      assertTrue(p.none { it == ImageProgress.Layouting })
      assertEquals(LayoutKind.SIMPLE, done(p).layoutKind)
    }
  }

  @Test
  fun everyFailureFallsBackToSimple() = runTest {
    val cases: List<suspend () -> LayoutResult> =
      LayoutFailure.entries.map { f -> suspend { LayoutResult.Failed(f) as LayoutResult } } +
        listOf<suspend () -> LayoutResult>(
          { LayoutResult.Reply(LayoutFixtures.MALFORMED_REPLY) },
          { LayoutResult.Reply("""{"blocks":[]}""") },
          { throw IllegalStateException("boom") },
          { awaitCancellation() },
        )
    for (c in cases) {
      val p = run(translator(Scripted(c)))
      val r = done(p)
      assertEquals(LayoutKind.SIMPLE, r.layoutKind)
      assertTrue(r.blocks.isNotEmpty() && r.blocks.all { it.translation != null })
    }
  }

  @Test
  fun failedAiLayoutKeepsReasonLogsItAndSurvivesSwap() = runTest {
    val logged = mutableListOf<LayoutAttempt>()
    val attempt = LayoutAttempt("main/m:free", LayoutFailure.RATE_LIMITED, 429)
    val t =
      translator(
        Scripted { LayoutResult.Failed(LayoutFailure.RATE_LIMITED, listOf(attempt)) },
        log = { logged += it },
      )
    assertEquals(listOf(attempt), done(run(t)).layoutFailures)
    assertEquals(listOf(attempt), logged)
    assertEquals(listOf(attempt), done(run(t, Direction.VI_EN)).layoutFailures)
    assertEquals(1, logged.size)
  }

  @Test
  fun successfulAiLayoutHasNoFailures() = runTest {
    val r = done(run(translator(Scripted { LayoutResult.Reply(LayoutFixtures.CHAT_REPLY) })))
    assertTrue(r.layoutFailures.isEmpty())
  }

  @Test
  fun hangingAnalyzerTimesOutInVirtualTime() = runTest {
    val a = Scripted { awaitCancellation() }
    val p = run(translator(a))
    assertEquals(LayoutKind.SIMPLE, done(p).layoutKind)
    assertTrue(testScheduler.currentTime in 20_000..20_001)
  }

  @Test
  fun leftOutLinesAreKeptAndTranslated() = runTest {
    val reply =
      """{"blocks":[
        {"type":"message","side":"left","lines":[1,2]},
        {"type":"message","side":"right","lines":[4,6,7]},
        {"type":"message","side":"left","lines":[9]}
      ]}"""
    val r = done(run(translator(Scripted { LayoutResult.Reply(reply) })))
    assertEquals(LayoutKind.AI, r.layoutKind)
    val texts = r.blocks.joinToString("\n") { it.text }
    for (l in LayoutFixtures.CHAT_LINES) assertTrue(texts.contains(l.text), l.text)
    assertTrue(r.blocks.all { it.translation != null })
  }

  @Test
  fun swapDoesNotCallAnalyzerAgain() = runTest {
    val a = Scripted { LayoutResult.Reply(LayoutFixtures.CHAT_REPLY) }
    val t = translator(a)
    run(t)
    val p = run(t, Direction.VI_EN)
    assertEquals(1, a.calls)
    assertTrue(p.none { it == ImageProgress.Layouting })
    assertEquals(LayoutKind.AI, done(p).layoutKind)
  }

  @Test
  fun noOpenRouterKeyFallsBackWithRealAnalyzer() = runTest {
    val real =
      OpenRouterLayoutAnalyzer(
        OkHttpClient(),
        InMemoryKeyStore(),
        FakeSettingsRepository(allowed),
        limiter,
        usage,
        io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog(),
        clock,
        encoder = { byteArrayOf(1) },
      )
    val r = done(run(translator(real)))
    assertEquals(LayoutKind.SIMPLE, r.layoutKind)
    // Only the one text turn was counted; the layout call never left the phone.
    assertEquals(1, usage.usage(clock.instant()).calls)
  }

  private fun chatBody() =
    """{"choices":[{"message":{"content":${JsonPrimitive(LayoutFixtures.CHAT_REPLY)}}}]}"""

  private suspend fun realRun(
    server: MockWebServer,
    l: FakeRateLimiter = limiter,
  ): ImageTranslation {
    val real =
      OpenRouterLayoutAnalyzer(
        OkHttpClient(),
        InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
        FakeSettingsRepository(allowed),
        l,
        usage,
        io.github.minhhoang2608.devcaption.data.fake.FakeModelCatalog(),
        clock,
        encoder = { byteArrayOf(1) },
        baseUrl = server.url("/"),
      )
    return withContext(Dispatchers.Default) { done(run(translator(real))) }
  }

  @Test
  fun normalScreenshotCostsAtMostThreeCalls() = runTest {
    val server = MockWebServer().also { it.start() }
    try {
      server.enqueue(MockResponse().setBody(chatBody()))
      val r = realRun(server)
      assertEquals(LayoutKind.AI, r.layoutKind)
      assertTrue(usage.usage(clock.instant()).calls <= 3)
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun backupModelAfterMainFailureStillWithinBudget() = runTest {
    val server = MockWebServer().also { it.start() }
    try {
      server.enqueue(MockResponse().setResponseCode(500))
      server.enqueue(MockResponse().setBody(chatBody()))
      val r = realRun(server)
      assertEquals(LayoutKind.AI, r.layoutKind)
      assertTrue(usage.usage(clock.instant()).calls <= 3)
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun exhaustedSharedLimiterSendsNoLayoutRequestAndFallsBackToSimple() = runTest {
    val server = MockWebServer().also { it.start() }
    try {
      server.enqueue(MockResponse().setBody(chatBody()))
      val exhausted = FakeRateLimiter(allow = false)
      val r = realRun(server, exhausted)
      assertEquals(0, server.requestCount)
      assertTrue(exhausted.attempts >= 1)
      assertEquals(LayoutKind.SIMPLE, r.layoutKind)
      assertTrue(r.blocks.isNotEmpty())
      assertTrue(r.blocks.filter { it.type != BlockType.CODE }.all { it.translation != null })
    } finally {
      server.shutdown()
    }
  }
}
