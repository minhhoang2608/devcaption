package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OpenRouterSessionSummarizerTest {
  private fun failure(r: SummarizeResult) = (r as SummarizeResult.Failure).reason

  @Test
  fun codeSurvivesByteForByteAndIsMaskedInThePrompt() = runTest {
    val engine = RecordingEngine { p, _ -> "Chạy ⟦0⟧, xem ⟦1⟧, bản ⟦2⟧." }
    val rig = SummarizerRig(engine)
    val result =
      rig.summarizer.summarize(
        rig.detail(0 to "Run `npm ci` then read https://example.com/docs for v2.3.1")
      )
    val prompt = engine.calls.single().first
    for (raw in listOf("`npm ci`", "https://example.com/docs", "v2.3.1")) {
      assertFalse(prompt.user.contains(raw), raw)
    }
    assertTrue(prompt.user.contains("⟦0⟧"))
    assertEquals(
      SummarizeResult.Success("Chạy `npm ci`, xem https://example.com/docs, bản v2.3.1."),
      result,
    )
  }

  @Test
  fun emptyGroupIsNotStored() = runTest {
    val engine = RecordingEngine { _, _ -> SummaryFixtures.LIVE_REPLY }
    val rig = SummarizerRig(engine)
    val result = rig.summarizer.summarize(rig.detail(0 to "Open the terminal"))
    val text = (result as SummarizeResult.Success).text
    assertFalse(text.contains("Câu hỏi còn mở"))
    assertTrue(text.contains("Các ý chính"))
  }

  @Test
  fun summaryThatDropsOrRepeatsAPlaceholderStillRestores() = runTest {
    val engine = RecordingEngine { _, _ -> "Chỉ ⟦1⟧ và ⟦1⟧." }
    val rig = SummarizerRig(engine)
    val result = rig.summarizer.summarize(rig.detail(0 to "Run `npm ci` and v2.3.1"))
    assertEquals(SummarizeResult.Success("Chỉ v2.3.1 và v2.3.1."), result)
  }

  @Test
  fun unknownPlaceholderTriesNextModelThenFails() = runTest {
    val engine = RecordingEngine { _, model -> if (model == "a/a:free") "⟦9⟧" else "ổn" }
    val rig = SummarizerRig(engine)
    assertEquals(
      SummarizeResult.Success("ổn"),
      rig.summarizer.summarize(rig.detail(0 to "Run `npm ci`")),
    )
    assertEquals(listOf("a/a:free", "b/b:free"), engine.calls.map { it.second })

    val bad = RecordingEngine { _, _ -> "⟦9⟧" }
    val rig2 = SummarizerRig(bad)
    assertEquals(
      SummaryFailure.API_ERROR,
      failure(rig2.summarizer.summarize(rig2.detail(0 to "Run `npm ci`"))),
    )
  }

  @Test
  fun leakedPlaceholderRuleLineIsDropped() = runTest {
    val engine = RecordingEngine { _, _ -> SummaryFixtures.PHONE_REPLY }
    val rig = SummarizerRig(engine)
    val text =
      (rig.summarizer.summarize(rig.detail(0 to "Open the terminal")) as SummarizeResult.Success)
        .text
    assertFalse(text.contains("⟦") || text.contains("⟧"))
    assertFalse(text.contains("Ký hiệu định dạng"))
    assertTrue(text.contains("Mở terminal"))
  }

  @Test
  fun onlyStrayMarkersTriesNextModelThenFails() = runTest {
    val engine = RecordingEngine { _, model -> if (model == "a/a:free") "- ⟦số⟧" else "ổn" }
    val rig = SummarizerRig(engine)
    assertEquals(
      SummarizeResult.Success("ổn"),
      rig.summarizer.summarize(rig.detail(0 to "Open the terminal")),
    )
    val bad = RecordingEngine { _, _ -> "⟦số⟧" }
    val rig2 = SummarizerRig(bad)
    assertEquals(
      SummaryFailure.API_ERROR,
      failure(rig2.summarizer.summarize(rig2.detail(0 to "Open the terminal"))),
    )
  }

  @Test
  fun emptyTranscriptMakesNoCall() = runTest {
    val engine = RecordingEngine { _, _ -> "x" }
    val rig = SummarizerRig(engine)
    assertEquals(SummaryFailure.API_ERROR, failure(rig.summarizer.summarize(rig.detail())))
    assertTrue(engine.calls.isEmpty())
  }

  @Test
  fun captionsKeepTheirReserveAndTheSummaryGivesUpAfterTheWait() = runTest {
    val engine = RecordingEngine { _, _ -> "ok" }
    val limiter = io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter(capacity = 18)
    repeat(12) { limiter.tryAcquire() } // captions took 12, 6 left = the reserve
    val rig = SummarizerRig(engine, rateLimiter = limiter, maxWaitMs = 5_000)
    val before = limiter.attempts
    val result = rig.summarizer.summarize(rig.detail(0 to "hello there"))
    assertEquals(SummaryFailure.NO_CALLS_LEFT, failure(result))
    assertEquals(before, limiter.attempts)
    assertEquals(5_000L, currentTime)
    assertTrue(engine.calls.isEmpty())
  }

  @Test
  fun goesAheadWhenTheWindowRefillsDuringTheWait() = runTest {
    val engine = RecordingEngine { _, _ -> "ok" }
    val limiter = io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter(capacity = 18)
    repeat(15) { limiter.tryAcquire() }
    val rig = SummarizerRig(engine, rateLimiter = limiter)
    val job = async { rig.summarizer.summarize(rig.detail(0 to "hello there")) }
    testScheduler.advanceTimeBy(3_000)
    limiter.refill()
    assertEquals(SummarizeResult.Success("ok"), job.await())
  }

  @Test
  fun deniedLimiterGivesNoCallsLeft() = runTest {
    val engine = RecordingEngine { _, _ -> "ok" }
    val rig =
      SummarizerRig(
        engine,
        rateLimiter = io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter(allow = false),
      )
    assertEquals(
      SummaryFailure.NO_CALLS_LEFT,
      failure(rig.summarizer.summarize(rig.detail(0 to "hello there"))),
    )
    assertTrue(engine.calls.isEmpty())
  }

  @Test
  fun usageIsRecordedOnTheUtcDateOfEachRequest() = runTest {
    val usage = FakeUsageCounter()
    val engine = RecordingEngine { _, _ -> "ok" }
    for (at in listOf("2026-12-24T23:59:00Z", "2026-12-25T00:01:00Z")) {
      val rig =
        SummarizerRig(engine, usage = usage, clock = Clock.fixed(Instant.parse(at), ZoneOffset.UTC))
      rig.summarizer.summarize(rig.detail(0 to "hello there"))
    }
    val days = usage.lastDays(Instant.parse("2026-12-25T12:00:00Z"), 2)
    assertEquals(listOf("2026-12-24" to 1, "2026-12-25" to 1), days.map { it.date to it.llmCalls })
  }

  @Test
  fun noKeyMakesNoCall() = runTest {
    val engine = RecordingEngine { _, _ -> "ok" }
    val rig = SummarizerRig(engine, withKey = false)
    assertEquals(
      SummaryFailure.NO_KEY,
      failure(rig.summarizer.summarize(rig.detail(0 to "hello there"))),
    )
    assertTrue(engine.calls.isEmpty())
  }

  private val groupedReply =
    "# Cuộc họp kỹ thuật\n## Chủ đề\nA\n## Quyết định đã chốt\n- x\n## Việc cần làm\n- y\n## Các ý chính\n- z"

  @Test
  fun oneSpeakerPromptAndReplyHaveNoDecisionsTasksOrTitle() = runTest {
    val engine = RecordingEngine { _, _ -> groupedReply }
    val rig = SummarizerRig(engine)
    val result = rig.summarizer.summarize(rig.detail(0 to "Open the terminal", 0 to "Then run it"))
    assertFalse(engine.calls.single().first.system.contains("- Quyết định đã chốt"))
    assertEquals(SummarizeResult.Success("## Chủ đề\nA\n## Các ý chính\n- z"), result)
  }

  @Test
  fun twoSpeakersKeepDecisionsAndTasks() = runTest {
    val engine = RecordingEngine { _, _ -> "## Chủ đề\nA\n## Quyết định đã chốt\n- x" }
    val rig = SummarizerRig(engine)
    val result = rig.summarizer.summarize(rig.detail(0 to "Open it", 1 to "Ok, we ship it"))
    assertTrue(engine.calls.single().first.system.contains("- Quyết định đã chốt"))
    assertEquals(SummarizeResult.Success("## Chủ đề\nA\n## Quyết định đã chốt\n- x"), result)
  }

  @Test
  fun blankSegmentsOfASecondSpeakerDoNotCount() = runTest {
    val engine = RecordingEngine { _, _ -> "ổn" }
    val rig = SummarizerRig(engine)
    rig.summarizer.summarize(rig.detail(0 to "Open it", 1 to " "))
    assertFalse(engine.calls.single().first.system.contains("- Quyết định đã chốt"))
  }

  @Test
  fun cjkReplyMovesToNextModel() = runTest {
    val engine = RecordingEngine { _, m -> if (m == "a/a:free") "Chỉ提到 ổn" else "Sạch" }
    val rig = SummarizerRig(engine)
    assertEquals(
      SummarizeResult.Success("Sạch"),
      rig.summarizer.summarize(rig.detail(0 to "Open the terminal")),
    )
    assertEquals(2, engine.calls.size)
  }

  @Test
  fun cjkInEveryReplyIsStripped() = runTest {
    val engine = RecordingEngine { _, _ -> "Chỉ提到 ổn" }
    val rig = SummarizerRig(engine)
    assertEquals(
      SummarizeResult.Success("Chỉ ổn"),
      rig.summarizer.summarize(rig.detail(0 to "Open the terminal")),
    )
    assertEquals(2, engine.calls.size)
  }

  @Test
  fun cjkReplyThenFailingModelIsStripped() = runTest {
    val engine = RecordingEngine { _, m ->
      if (m == "a/a:free") "Chỉ 提到 ổn" else throw IllegalStateException()
    }
    val rig = SummarizerRig(engine)
    assertEquals(
      SummarizeResult.Success("Chỉ ổn"),
      rig.summarizer.summarize(rig.detail(0 to "Open the terminal")),
    )
  }

  @Test
  fun cjkFromTheTranscriptIsAccepted() = runTest {
    val engine = RecordingEngine { _, _ -> "Họp ở 东京" }
    val rig = SummarizerRig(engine)
    assertEquals(
      SummarizeResult.Success("Họp ở 东京"),
      rig.summarizer.summarize(rig.detail(0 to "Meeting in 东京")),
    )
    assertEquals(1, engine.calls.size)
  }

  @Test
  fun numberedEmptyGroupIsNotStored() = runTest {
    val reply =
      "**Các ý chính:**\n* Mở terminal\n4. Câu hỏi còn mở\nKhông có câu hỏi nào được nêu bật trong bản ghi."
    val rig = SummarizerRig(RecordingEngine { _, _ -> reply })
    val result = rig.summarizer.summarize(rig.detail(0 to "Open the terminal"))
    assertEquals(SummarizeResult.Success("**Các ý chính:**\n* Mở terminal"), result)
  }
}
