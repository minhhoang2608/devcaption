package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Shared pieces of the session-summarizer tests. */
class SummarizerRig(
  val engine: PromptCompletionEngine,
  val models: List<String> = listOf("a/a:free", "b/b:free"),
  withKey: Boolean = true,
  val rateLimiter: FakeRateLimiter = FakeRateLimiter(),
  val usage: FakeUsageCounter = FakeUsageCounter(dailyCap = 1000),
  val clock: Clock = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC),
  val tokenBudget: Int = TranscriptChunker.DEFAULT_TOKEN_BUDGET,
  maxWaitMs: Long = 60_000,
  perMinuteLimit: Boolean = true,
) {
  val sessions = FakeSessionRepository.empty()
  val glossary = FakeGlossaryRepository()
  val availability = FakeModelAvailability()
  private val keys =
    InMemoryKeyStore(if (withKey) mapOf(KeyService.OPENROUTER to "k") else emptyMap())
  val summarizer =
    OpenRouterSessionSummarizer(
      engine = engine,
      keyStore = keys,
      settings =
        FakeSettingsRepository(
          AppSettings(models = models, offlineOnly = false, perMinuteLimit = perMinuteLimit)
        ),
      availability = availability,
      glossary = glossary,
      sessions = sessions,
      labels = SpeakerLabels("Người %d"),
      me = "Tôi",
      rateLimiter = rateLimiter,
      usageCounter = usage,
      clock = clock,
      tokenBudget = tokenBudget,
      maxWaitMs = maxWaitMs,
    )

  fun detail(vararg turns: Pair<Int, String>): SessionDetail {
    val summary = SessionSummary(1, "t", 0, 60, 0, 0)
    return SessionDetail(
      summary,
      turns.mapIndexed { i, (speaker, text) ->
        TranscriptSegment(i + 1L, 1, speaker, i * 1000L, text, null, null)
      },
    )
  }
}

/** Answers every call with [reply] (given the prompt and model), and records the calls. */
class RecordingEngine(private val reply: (Prompt, String) -> String) : PromptCompletionEngine {
  val calls = mutableListOf<Pair<Prompt, String>>()

  override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
    calls += prompt to model
    return TranslateResult(reply(prompt, model), TranslationSource.OPENROUTER, model = model)
  }
}
