package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.data.fake.E2eImageScenario
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeImageSource
import io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeTextRecognizer
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.FallbackTranslateEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ProtectedModelTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ProtectedTranslateEngine
import io.github.minhhoang2608.devcaption.domain.ScriptedOfflineEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The Fakes used by the UI and E2E must give the same result as the real classes. */
class FakeImageFixtureParityTest {
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val ref = ImageRef("content://img/1")

  /** Online model that translates prose with the fixture table and leaves placeholders alone. */
  private class FixtureModel : ModelTranslateEngine {
    override suspend fun translate(text: String, direction: Direction, model: String) =
      TranslateResult(
        text.split("\n\n").joinToString("\n\n") {
          if (it.startsWith("⟦")) it else FakeImageTranslator.FIXTURE_TRANSLATIONS[it] ?: "vi:$it"
        },
        TranslationSource.OPENROUTER,
        model = model,
      )
  }

  private fun real(): ImageTranslatorImpl {
    val engine =
      FallbackTranslateEngine(
        ProtectedModelTranslateEngine(FixtureModel()),
        BlockwiseOfflineEngine(ProtectedTranslateEngine(ScriptedOfflineEngine())),
        FakeSettingsRepository(AppSettings(models = listOf("a"), offlineOnly = false)),
        InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "k")),
        FakeRateLimiter(),
        FakeUsageCounter(dailyCap = 1000),
        clock,
        FakeModelAvailability(),
      )
    val scenario = E2eImageScenario.NORMAL
    return ImageTranslatorImpl(
      FakeImageSource(scenario),
      FakeTextRecognizer(scenario),
      engine,
      FakeHistoryRepository(),
      clock,
      FakeSettingsRepository(AppSettings()),
      ThrowingLayoutAnalyzer,
    )
  }

  private fun fake() =
    FakeImageTranslator(
      FakeImageSource(E2eImageScenario.NORMAL),
      FakeTextRecognizer(E2eImageScenario.NORMAL),
    )

  private suspend fun result(t: ImageTranslator) =
    (t.translate(ref, Direction.EN_VI).toList().last() as ImageProgress.Done).result

  @Test
  fun fakeAndRealGiveSameBlocksOrderAndCode() = runTest {
    val r = result(real())
    val f = result(fake())
    assertEquals(r.blocks.map { it.text }, f.blocks.map { it.text })
    assertEquals(r.blocks.map { it.translation }, f.blocks.map { it.translation })
    assertEquals("ERR_SESSION_401", f.blocks.last().translation)
    assertEquals("ERR_SESSION_401", r.blocks.last().translation)
    assertEquals(r.direction, f.direction)
    assertEquals(r.source, f.source)
  }
}
