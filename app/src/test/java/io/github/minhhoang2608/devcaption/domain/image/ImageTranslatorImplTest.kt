package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.FallbackTranslateEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.PlaceholderMismatch
import io.github.minhhoang2608.devcaption.domain.ProtectedModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ProtectedTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ScriptedOfflineEngine
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImageTranslatorImplTest {
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val limiter = FakeRateLimiter()
  private val history = FakeHistoryRepository()
  private val offline = ScriptedOfflineEngine()
  private val ref = ImageRef("content://img/1")

  private class FakeImage : LoadedImage {
    override val width = 100
    override val height = 100
  }

  private class FakeSource(var fail: Boolean = false) : ImageSource {
    var opens = 0

    override suspend fun open(ref: ImageRef): LoadedImage {
      opens++
      if (fail) throw ImageOpenError("no")
      return FakeImage()
    }
  }

  private class FakeRecognizer(var lines: List<RecognizedLine>) : TextRecognizer {
    var reads = 0

    override suspend fun recognize(image: LoadedImage): List<RecognizedLine> {
      reads++
      return lines
    }
  }

  private fun line(text: String, top: Int) =
    RecognizedLine(0, text, TextBox(10, top, 310, top + 20))

  private val expired = line("Your session has expired. Sign in again to continue.", 100)
  private val code = line("ERR_SESSION_401", 300)

  private val source = FakeSource()
  private val recognizer = FakeRecognizer(listOf(expired, code))

  /** Online model seeing the masked text: translates every prose part, keeps placeholders. */
  private class EchoModel : ModelTranslateEngine {
    val texts = mutableListOf<String>()
    var transform: suspend (String) -> String = { t ->
      t.split("\n\n").joinToString("\n\n") { if (it.startsWith("⟦")) it else "vi:$it" }
    }

    override suspend fun translate(text: String, direction: Direction, model: String) =
      TranslateResult(transform(text), TranslationSource.OPENROUTER, model = model).also {
        texts += text
      }
  }

  private val online = EchoModel()
  private val settings = AppSettings(models = listOf("a", "b"), offlineOnly = false)

  private fun chain(): TranslateEngine =
    FallbackTranslateEngine(
      ProtectedModelTranslateEngine(online),
      BlockwiseOfflineEngine(ProtectedTranslateEngine(offline)),
      FakeSettingsRepository(settings),
      InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
      limiter,
      usage,
      clock,
      FakeModelAvailability(),
    )

  private fun translator(
    engine: TranslateEngine = chain(),
    maxTurnChars: Int = 1_500,
    imageSettings: AppSettings = AppSettings(),
    analyzer: LayoutAnalyzer = ThrowingLayoutAnalyzer,
    layoutTimeoutMillis: Long = 20_000,
  ) =
    ImageTranslatorImpl(
      source,
      recognizer,
      engine,
      history,
      clock,
      FakeSettingsRepository(imageSettings),
      analyzer,
      maxTurnChars = maxTurnChars,
      layoutTimeoutMillis = layoutTimeoutMillis,
    )

  private suspend fun run(
    t: ImageTranslatorImpl,
    direction: Direction? = null,
  ): List<ImageProgress> = t.translate(ref, direction).toList()

  private suspend fun llmCalls() = usage.usage(clock.instant()).calls

  private suspend fun history() = history.observe("", false).first()

  private fun done(p: List<ImageProgress>) = (p.last() as ImageProgress.Done).result

  @Test
  fun ac1_translatesProseAndKeepsCodeByteForByte() = runTest {
    val p = run(translator())
    assertEquals(listOf(ImageProgress.Reading, ImageProgress.Translating), p.take(2))
    val r = done(p)
    assertEquals(Direction.EN_VI, r.direction)
    assertEquals("OpenRouter · free", r.source.label)
    assertEquals("vi:Your session has expired. Sign in again to continue.", r.blocks[0].translation)
    assertEquals("ERR_SESSION_401", r.blocks[1].translation)
    assertEquals(BlockType.CODE, r.blocks[1].type)
    assertTrue(online.texts.none { it.contains("ERR_SESSION_401") })
    assertEquals(1, online.texts.size)
  }

  @Test
  fun ac2_directionDetectedFromMajorityOfLetters() {
    val vi = line("Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.", 0)
    val en = line("ok", 30)
    assertEquals(Direction.VI_EN, ImageDirection.detect(listOf(vi, en)))
    assertEquals(Direction.EN_VI, ImageDirection.detect(listOf(expired, line("không", 30))))
    assertEquals(Direction.EN_VI, ImageDirection.detect(emptyList()))
  }

  @Test
  fun ac2_explicitDirectionOverridesWithoutRereading() = runTest {
    recognizer.lines = listOf(expired)
    val t = translator()
    assertEquals(Direction.EN_VI, done(run(t)).direction)
    val again = run(t, Direction.VI_EN)
    assertEquals(listOf(ImageProgress.Reading, ImageProgress.Translating), again.take(2))
    assertEquals(Direction.VI_EN, done(again).direction)
    assertEquals(1, source.opens)
    assertEquals(1, recognizer.reads)
  }

  @Test
  fun ac2_nullDirectionReadsAgain() = runTest {
    val t = translator()
    run(t)
    run(t)
    assertEquals(2, recognizer.reads)
  }

  @Test
  fun ac3_everyTurnIsOneCountedCall() = runTest {
    recognizer.lines = listOf(line("a".repeat(100), 0), line("b".repeat(100), 100))
    val r = done(run(translator(maxTurnChars = 150)))
    assertEquals(2, online.texts.size)
    assertEquals(2, llmCalls())
    assertEquals(2, limiter.attempts)
    assertEquals("vi:" + "a".repeat(100), r.blocks[0].translation)
    assertEquals("vi:" + "b".repeat(100), r.blocks[1].translation)
  }

  @Test
  fun ac3_blocksShareOneTurnWithBoundaries() = runTest {
    recognizer.lines = listOf(line("First block.", 0), line("Second block.", 100))
    val r = done(run(translator()))
    assertEquals(1, online.texts.size)
    assertTrue(online.texts[0].contains("⟦"))
    assertEquals("vi:First block.", r.blocks[0].translation)
    assertEquals("vi:Second block.", r.blocks[1].translation)
  }

  @Test
  fun ac3_limiterFullFallsBackToMlKitBlockByBlock() = runTest {
    limiter.allow = false
    recognizer.lines = listOf(line("First block.", 0), line("Second block.", 100))
    val r = done(run(translator()))
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals("offline:First block.", r.blocks[0].translation)
    assertEquals("offline:Second block.", r.blocks[1].translation)
    assertEquals(2, offline.calls)
    assertEquals(0, online.texts.size)
    assertEquals(0, llmCalls())
  }

  @Test
  fun ac3_lostBoundaryFallsBackOffline() = runTest {
    recognizer.lines = listOf(line("First block.", 0), line("Second block.", 100))
    online.transform = { "vi:one text without any boundary" }
    val r = done(run(translator()))
    assertEquals(TranslationSource.MLKIT, r.source)
    assertEquals("offline:Second block.", r.blocks[1].translation)
  }

  @Test
  fun lostBoundaryWithoutFallbackFails() = runTest {
    recognizer.lines = listOf(line("First block.", 0), line("Second block.", 100))
    val engine =
      object : TranslateEngine {
        override suspend fun translate(text: String, direction: Direction) =
          TranslateResult("no boundary", TranslationSource.OPENROUTER)
      }
    val last = run(translator(engine)).last()
    assertTrue(last is ImageProgress.Failed && last.error is PlaceholderMismatch)
    assertTrue(history().isEmpty())
  }

  @Test
  fun ac4_noTextAndOpenFailed() = runTest {
    recognizer.lines = emptyList()
    assertEquals(listOf(ImageProgress.Reading, ImageProgress.NoText), run(translator()))
    recognizer.lines = listOf(line("   ", 0))
    assertEquals(ImageProgress.NoText, run(translator()).last())
    source.fail = true
    assertEquals(listOf(ImageProgress.Reading, ImageProgress.OpenFailed), run(translator()))
    assertTrue(history().isEmpty())
  }

  @Test
  fun ac4_cancelStopsWorkAndWritesNoHistory() = runTest {
    val gate = CompletableDeferred<Unit>()
    var engineCalls = 0
    val engine =
      object : TranslateEngine {
        override suspend fun translate(text: String, direction: Direction): TranslateResult {
          engineCalls++
          gate.await()
          return TranslateResult("vi", TranslationSource.OPENROUTER)
        }
      }
    recognizer.lines = listOf(line("a".repeat(100), 0), line("b".repeat(100), 100))
    val seen = mutableListOf<ImageProgress>()
    val job = launch {
      translator(engine, maxTurnChars = 150).translate(ref).collect { seen += it }
    }
    runCurrent()
    assertEquals(1, engineCalls)
    job.cancel()
    gate.complete(Unit)
    runCurrent()
    assertEquals(1, engineCalls)
    assertFalse(seen.any { it is ImageProgress.Done })
    assertTrue(history().isEmpty())
  }

  @Test
  fun ac5_successWritesOneHistoryEntry() = runTest {
    val r = done(run(translator()))
    val items = history()
    assertEquals(1, items.size)
    assertEquals(expired.text + "\n" + code.text, items[0].source)
    assertEquals(r.plainText(), items[0].result)
    assertEquals(Direction.EN_VI, items[0].direction)
    assertEquals("OpenRouter · free", items[0].engine)
  }

  @Test
  fun ac5_failedErrorCarriesNoRecognisedText() = runTest {
    val engine =
      object : TranslateEngine {
        override suspend fun translate(text: String, direction: Direction): TranslateResult =
          throw IllegalStateException("boom")
      }
    val last = run(translator(engine)).last() as ImageProgress.Failed
    assertFalse(last.error.toString().contains("session"))
    assertFalse(last.error?.message.orEmpty().contains("session"))
    assertTrue(history().isEmpty())
  }

  @Test
  fun onlyCodeBlocksMakeNoEngineCall() = runTest {
    recognizer.lines = listOf(code)
    val r = done(run(translator()))
    assertEquals(0, online.texts.size)
    assertEquals(TranslationSource.OPENROUTER, r.source)
    assertEquals("ERR_SESSION_401", r.plainText())
  }
}
