package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveTranslatorTest {
  private val secret = "sk-or-test-secret"
  private val clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC)
  private val usage = FakeUsageCounter(dailyCap = 1000)
  private val availability = FakeModelAvailability()
  private val offline = ScriptedOfflineEngine()
  private var keys = InMemoryKeyStore(mapOf(KeyService.OPENROUTER to secret))
  private var settings = AppSettings(models = listOf("a", "b"))

  private class Online(var behavior: suspend (Prompt, String) -> String) : PromptCompletionEngine {
    val prompts = mutableListOf<Prompt>()
    val models = mutableListOf<String>()

    override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
      prompts += prompt
      models += model
      return TranslateResult(behavior(prompt, model), TranslationSource.OPENROUTER, model = model)
    }
  }

  /** Streams [steps] (wait, whole text so far), then answers with the last text. */
  private class Streaming(
    private val steps: List<Pair<Long, String>>,
    private val finishAfterMs: Long = 0,
  ) : PromptCompletionEngine {
    override suspend fun complete(prompt: Prompt, model: String): TranslateResult =
      error("live captions stream")

    override suspend fun stream(
      prompt: Prompt,
      model: String,
      onText: suspend (String) -> Unit,
    ): TranslateResult {
      for ((wait, text) in steps) {
        delay(wait)
        onText(text)
      }
      delay(finishAfterMs)
      return TranslateResult(steps.last().second, TranslationSource.OPENROUTER, model = model)
    }
  }

  private fun translator(
    online: PromptCompletionEngine,
    offlineEngine: TranslateEngine = offline,
    limiter: RateLimiter? = null,
    latencyLog: LatencyLog = NoLatencyLog,
  ) =
    RealLiveTranslator(
      online,
      offlineEngine,
      FakeSettingsRepository(settings),
      keys,
      FakeGlossaryRepository(),
      usage,
      availability,
      clock,
      rateLimiter = limiter,
      latencyLog = latencyLog,
    )

  private fun batch(vararg s: String, engine: CaptionEngine = CaptionEngine.Llm) =
    CaptionBatch(0, CaptionFlushReason.Window, 0, s.toList(), engine)

  private suspend fun llm() = usage.usage(clock.instant()).calls

  private class FailureLog : LatencyLog {
    val failed = mutableListOf<FailedAttempt>()

    override fun reply(entry: LatencyEntry) = Unit

    override fun attemptFailed(attempt: FailedAttempt) {
      failed += attempt
    }
  }

  @Test
  fun everyFailedOnlineAttemptIsLoggedOnceWithModelStatusAndReason() = runTest {
    val cases =
      listOf<Pair<Exception, Pair<Int?, FailureReason>>>(
        ModelNotFound(400) to (400 to FailureReason.BadRequest),
        NoCredit() to (402 to FailureReason.NoCredit),
        ServerError(403) to (403 to FailureReason.NotAllowed),
        RateLimited() to (429 to FailureReason.RateLimited),
        ServerError(500) to (500 to FailureReason.Server),
        ServerError(503) to (503 to FailureReason.Server),
        Timeout() to (null to FailureReason.Timeout),
        IOException("boom $secret") to (null to FailureReason.Other),
      )
    for ((error, expected) in cases) {
      availability.clear("a")
      val log = FailureLog()
      val online = Online { _, _ -> throw error }
      translator(online, latencyLog = log).translate(batch("hello there"), LiveContext())
      assertEquals(
        listOf(FailedAttempt("a", expected.first, expected.second)),
        log.failed.take(1),
        error.toString(),
      )
      log.failed.forEach {
        assertFalse(it.line().contains(secret))
        assertFalse(it.line().contains("hello there"))
      }
    }
  }

  @Test
  fun successLogsNoFailure() = runTest {
    val log = FailureLog()
    translator(Online { _, _ -> "xin chào" }, latencyLog = log)
      .translate(batch("hello"), LiveContext())
    assertTrue(log.failed.isEmpty())
  }

  @Test
  fun oneCallPerBatchAndLinesMapOneToOne() = runTest {
    val online = Online { _, _ -> "một\nhai\nba" }
    val ctx = LiveContext()
    val r = translator(online).translate(batch("one", "two", "three"), ctx)
    assertEquals(1, online.prompts.size)
    assertEquals("one\ntwo\nthree", online.prompts[0].user)
    assertEquals(LiveSource.Online, r.source)
    assertEquals("a", r.model)
    assertEquals(listOf("một", "hai", "ba"), r.sentences.map { it.vietnamese })
    assertEquals(3, ctx.recent().size)
    assertEquals(1, llm())
  }

  @Test
  fun lineCountMismatchPutsAnswerOnFirstSentence() = runTest {
    val online = Online { _, _ -> "một\nhai" }
    val r = translator(online).translate(batch("one", "two", "three"), LiveContext())
    assertEquals(LiveSource.Online, r.source)
    assertEquals("một\nhai", r.sentences[0].vietnamese)
    assertNull(r.sentences[1].vietnamese)
    assertNull(r.sentences[2].vietnamese)
  }

  @Test
  fun codeSurvivesByteForByte() = runTest {
    val online = Online { _, _ -> "Chạy ⟦0⟧ để deploy" }
    val r =
      translator(online).translate(batch("Run `kubectl rollout restart` to deploy"), LiveContext())
    assertTrue(online.prompts[0].user.contains("⟦0⟧"))
    assertTrue(online.prompts[0].system.contains("Giữ tiếng Anh"))
    assertEquals("Chạy `kubectl rollout restart` để deploy", r.sentences[0].vietnamese)
  }

  @Test
  fun damagedPlaceholderFallsBackOffline() = runTest {
    val online = Online { _, _ -> "Chạy lệnh để deploy" }
    val r =
      translator(online).translate(batch("Run `kubectl rollout restart` to deploy"), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertTrue(offline.calls > 0)
    assertTrue(r.sentences[0].vietnamese!!.contains("`kubectl rollout restart`"))
  }

  @Test
  fun contextHoldsOnlySuccessfulSentencesAndFeedsNextPrompt() = runTest {
    val online = Online { _, _ -> "xin chào" }
    val ctx = LiveContext()
    val t = translator(online)
    t.translate(batch("hello"), ctx)
    t.translate(batch("again"), ctx)
    assertTrue(online.prompts[0].system.contains("- (chưa có)"))
    assertTrue(online.prompts[1].system.contains("- hello → xin chào"))
  }

  @Test
  fun offlineEngineBatchMakesNoOnlineCall() = runTest {
    val online = Online { _, _ -> "x" }
    val r = translator(online).translate(batch("hi", engine = CaptionEngine.Offline), LiveContext())
    assertEquals(0, online.prompts.size)
    assertEquals(LiveSource.Offline, r.source)
    assertEquals("offline:hi", r.sentences[0].vietnamese)
    assertEquals(0, llm())
    assertEquals(1, usage.lastDays(clock.instant(), 1).single().offlineCalls)
    assertEquals(LiveWarning.PerMinuteLimit, r.warning)
  }

  @Test
  fun offlineOnlySettingSkipsOnline() = runTest {
    settings = AppSettings(models = listOf("a"), offlineOnly = true)
    val online = Online { _, _ -> "x" }
    val r = translator(online).translate(batch("hi"), LiveContext())
    assertEquals(0, online.prompts.size)
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.OfflineOnly, r.warning)
  }

  @Test
  fun missingKeyGoesOfflineWithWarning() = runTest {
    keys = InMemoryKeyStore()
    val online = Online { _, _ -> "x" }
    val r = translator(online).translate(batch("hi"), LiveContext())
    assertEquals(0, online.prompts.size)
    assertEquals(LiveWarning.NoKey, r.warning)
  }

  @Test
  fun dailyCapReachedMakesNoCallAndNoRecord() = runTest {
    usage.dailyCap = 0
    val online = Online { _, _ -> "x" }
    val r = translator(online).translate(batch("hi"), LiveContext())
    assertEquals(0, online.prompts.size)
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(0, llm())
    assertEquals(LiveWarning.DailyCap, r.warning)
  }

  @Test
  fun timeoutAfterSixSecondsGoesOffline() = runTest {
    val online = Online { _, _ ->
      delay(7_000)
      "late"
    }
    val r = translator(online).translate(batch("hi"), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(6_000, currentTime)
    assertEquals(1, llm())
    assertEquals(LiveWarning.Timeout, r.warning)
  }

  @Test
  fun everyOnlineFailureFallsBackOfflineWithoutThrowing() = runTest {
    val errors =
      listOf<Throwable>(
        RateLimited(),
        NoCredit(),
        InvalidKey(),
        ServerError(500),
        Timeout(),
        EmptyResponse(),
        IOException("boom"),
        IllegalStateException("odd"),
      )
    for (e in errors) {
      val r = translator(Online { _, _ -> throw e }).translate(batch("hi"), LiveContext())
      assertEquals(LiveSource.Offline, r.source, e.toString())
      assertEquals("offline:hi", r.sentences[0].vietnamese)
      val expected =
        when (e) {
          is InvalidKey -> LiveWarning.InvalidKey
          is Timeout -> LiveWarning.Timeout
          else -> LiveWarning.ModelError
        }
      assertEquals(expected, r.warning, e.toString())
    }
  }

  @Test
  fun noModelLeftGoesOfflineWithModelError() = runTest {
    availability.markUnavailable("a")
    availability.markUnavailable("b")
    val online = Online { _, _ -> "x" }
    val r = translator(online).translate(batch("hi"), LiveContext())
    assertEquals(0, online.prompts.size)
    assertEquals(LiveWarning.ModelError, r.warning)
  }

  /** Answers like [Online] and reports [reasoning] tokens for each model. */
  private class Thinking(private val reasoning: Map<String, Int>) : PromptCompletionEngine {
    val models = mutableListOf<String>()

    override suspend fun complete(prompt: Prompt, model: String): TranslateResult {
      models += model
      return TranslateResult(
        "xin chào",
        TranslationSource.OPENROUTER,
        model = model,
        reasoningTokens = reasoning[model],
      )
    }
  }

  @Test
  fun aModelThatKeepsThinkingIsSkippedForLaterCards() = runTest {
    val online = Thinking(mapOf("a" to 633, "b" to 0))
    val t = translator(online)
    val first = t.translate(batch("hi"), LiveContext())
    t.translate(batch("there"), LiveContext())
    t.translate(batch("again"), LiveContext())
    assertEquals(listOf("a", "b", "b"), online.models)
    // The card that showed the thinking is still translated online.
    assertEquals(LiveSource.Online, first.source)
    assertEquals(633, first.reasoningTokens)
  }

  @Test
  fun everyModelThinkingStillUsesTheFirstOne() = runTest {
    val online = Thinking(mapOf("a" to 500, "b" to 500))
    val t = translator(online)
    repeat(3) { t.translate(batch("hi"), LiveContext()) }
    assertEquals(listOf("a", "b", "a"), online.models)
  }

  @Test
  fun onlineTranslationHasNoWarning() = runTest {
    val r = translator(Online { _, _ -> "xin chào" }).translate(batch("hi"), LiveContext())
    assertEquals(LiveSource.Online, r.source)
    assertNull(r.warning)
  }

  @Test
  fun invalidKeyAddsWarning() = runTest {
    val r = translator(Online { _, _ -> throw InvalidKey() }).translate(batch("hi"), LiveContext())
    assertEquals(LiveWarning.InvalidKey, r.warning)
  }

  @Test
  fun modelNotFoundMarksUnavailableAndGoesOffline() = runTest {
    val r =
      translator(Online { _, _ -> throw ModelNotFound() }).translate(batch("hi"), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertTrue("a" in availability.unavailable.first())
    assertEquals(LiveWarning.ModelError, r.warning)
  }

  @Test
  fun offlinePackMissingKeepsEnglishWithWarning() = runTest {
    val r =
      translator(Online { _, _ -> "x" }, ScriptedOfflineEngine(ready = false))
        .translate(batch("hi", "there", engine = CaptionEngine.Offline), LiveContext())
    assertEquals(listOf(null, null), r.sentences.map { it.vietnamese })
    assertEquals(listOf("hi", "there"), r.sentences.map { it.en })
    assertEquals(LiveWarning.OfflinePackMissing, r.warning)
  }

  @Test
  fun failedSentencesAddNothingToContext() = runTest {
    val ctx = LiveContext()
    translator(Online { _, _ -> "x" }, ScriptedOfflineEngine(ready = false))
      .translate(batch("hi", engine = CaptionEngine.Offline), ctx)
    assertTrue(ctx.recent().isEmpty())
  }

  @Test
  fun keyNeverAppearsInResultOrErrors() = runTest {
    val r =
      translator(Online { _, _ -> throw ServerError(500) }).translate(batch("hi"), LiveContext())
    assertFalse(r.toString().contains(secret))
    assertFalse(ServerError(500).toString().contains(secret))
  }

  @Test
  fun streamedTextIsShownPerSentenceAndNeverWithAHalfPlaceholder() = runTest {
    val online = Streaming(listOf(0L to "Chạy ⟦", 0L to "Chạy ⟦0⟧", 0L to "Chạy ⟦0⟧ để deploy"))
    val partials = mutableListOf<List<String?>>()
    val r =
      translator(online).translate(
        batch("Run `kubectl rollout restart` to deploy"),
        LiveContext(),
      ) {
        partials += it
      }
    assertEquals(
      listOf(
        listOf("Chạy"),
        listOf("Chạy `kubectl rollout restart`"),
        listOf("Chạy `kubectl rollout restart` để deploy"),
      ),
      partials,
    )
    assertTrue(partials.flatten().none { it!!.contains("⟦") })
    assertEquals("Chạy `kubectl rollout restart` để deploy", r.sentences[0].vietnamese)
    assertEquals(LiveSource.Online, r.source)
  }

  @Test
  fun leadingLabelIsStrippedFromStreamAndFinalReply() = runTest {
    val online =
      Streaming(
        listOf(
          0L to "**",
          0L to "**Bản dịch:**\n\nChúng",
          0L to "**Bản dịch:**\n\nChúng ta bắt đầu",
        )
      )
    val partials = mutableListOf<List<String?>>()
    val r = translator(online).translate(batch("We start"), LiveContext()) { partials += it }
    assertTrue(
      partials.flatten().none { it != null && (it.contains("Bản dịch") || it.contains("**")) }
    )
    assertEquals("Chúng ta bắt đầu", r.sentences[0].vietnamese)
  }

  @Test
  fun labelOnItsOwnLineKeepsLinesMapped() = runTest {
    val online = Online { _, _ -> "Bản dịch:\nMột\nHai" }
    val r = translator(online).translate(batch("one", "two"), LiveContext())
    assertEquals(listOf("Một", "Hai"), r.sentences.map { it.vietnamese })
  }

  @Test
  fun streamedLinesGoToTheirSentences() = runTest {
    val partials = mutableListOf<List<String?>>()
    translator(Streaming(listOf(0L to "một\nha", 0L to "một\nhai"))).translate(
      batch("one", "two"),
      LiveContext(),
    ) {
      partials += it
    }
    assertEquals(listOf(listOf("một", "ha"), listOf("một", "hai")), partials)
  }

  @Test
  fun aReplyThatHasStartedMayRunPastSixSeconds() = runTest {
    val online = Streaming(listOf(1_000L to "Đang dịch"), finishAfterMs = 8_000)
    val r = translator(online).translate(batch("hi"), LiveContext())
    assertEquals(LiveSource.Online, r.source)
    assertEquals("Đang dịch", r.sentences[0].vietnamese)
    assertEquals(9_000, currentTime)
  }

  @Test
  fun noTextWithinSixSecondsGoesOfflineWithTimeout() = runTest {
    val r = translator(Streaming(listOf(7_000L to "Muộn"))).translate(batch("hi"), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.Timeout, r.warning)
    assertEquals(6_000, currentTime)
  }

  @Test
  fun aStartedReplyStopsAtFifteenSeconds() = runTest {
    val online = Streaming(listOf(1_000L to "Đang"), finishAfterMs = 20_000)
    val r = translator(online).translate(batch("hi"), LiveContext())
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.Timeout, r.warning)
    assertEquals(15_000, currentTime)
  }

  private val chat = "Dạ, tôi đã sẵn sàng. Bạn có đoạn văn bản cần dịch không?"

  @Test
  fun shortReplyBatchUsesTableWithoutCall() = runTest {
    val online = Online { _, _ -> throw IllegalStateException("no call expected") }
    val r = translator(online).translate(batch("K?"), LiveContext())
    assertEquals("Ok?", r.sentences.single().vietnamese)
    assertTrue(online.models.isEmpty())
    assertEquals(0, llm())
  }

  @Test
  fun mixedBatchSendsOnlyOtherSentences() = runTest {
    val online = Online { _, _ -> "Cho lên luôn đi." }
    val r = translator(online).translate(batch("Okay", "Ship it."), LiveContext())
    assertEquals(listOf("Ok", "Cho lên luôn đi."), r.sentences.map { it.vietnamese })
    assertEquals(1, online.models.size)
    assertFalse(online.prompts.single().user.contains("Okay"))
  }

  @Test
  fun chatReplyTriesSecondModelThenOffline() = runTest {
    val online = Online { _, _ -> chat }
    val ctx = LiveContext()
    val r = translator(online, limiter = FakeRateLimiter()).translate(batch("Can you hear?"), ctx)
    assertEquals(listOf("a", "b"), online.models)
    assertEquals(LiveSource.Offline, r.source)
    assertEquals(LiveWarning.ModelError, r.warning)
    assertEquals("offline:Can you hear?", r.sentences.single().vietnamese)
    assertTrue(ctx.recent().none { it.toString().contains("sẵn sàng") })
  }

  @Test
  fun chatReplyWithoutLimiterGoesOffline() = runTest {
    val online = Online { _, _ -> chat }
    val r = translator(online).translate(batch("Can you hear?"), LiveContext())
    assertEquals(listOf("a"), online.models)
    assertEquals(LiveSource.Offline, r.source)
  }

  @Test
  fun lineCountMismatchJudgesWholeBatch() = runTest {
    val reply = "Vâng thưa ông\nChúng ta nên phát hành bản này hôm nay sau khi review\nĐược chứ"
    val online = Online { _, _ -> reply }
    val r =
      translator(online, limiter = FakeRateLimiter())
        .translate(batch("Yes sir", "We should ship the release today after review"), LiveContext())
    assertEquals(listOf("a"), online.models)
    assertEquals(LiveSource.Online, r.source)
  }
}
