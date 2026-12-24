package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.data.fake.FakeGlossaryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeModelAvailability
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeUsageCounter
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.openrouter.OpenRouterTranslateEngine
import io.github.minhhoang2608.devcaption.data.openrouter.openRouterClient
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Real [OpenRouterTranslateEngine] over MockWebServer inside the summarizer. */
class OpenRouterSessionSummarizerHttpTest {
  private lateinit var server: MockWebServer
  private val clock = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC)

  @BeforeEach fun setUp() = run { server = MockWebServer().also { it.start() } }

  @AfterEach fun tearDown() = server.shutdown()

  private fun summarizer(
    sessions: FakeSessionRepository = FakeSessionRepository.empty(),
    withKey: Boolean = true,
    usage: FakeUsageCounter = FakeUsageCounter(),
    budget: Int = TranscriptChunker.DEFAULT_TOKEN_BUDGET,
  ): OpenRouterSessionSummarizer {
    val settings = FakeSettingsRepository(AppSettings(models = listOf("a/a:free", "b/b:free")))
    val keys = InMemoryKeyStore(if (withKey) mapOf(KeyService.OPENROUTER to "k") else emptyMap())
    return OpenRouterSessionSummarizer(
      engine = OpenRouterTranslateEngine(openRouterClient(), keys, settings, server.url("/")),
      keyStore = keys,
      settings = settings,
      availability = FakeModelAvailability(),
      glossary = FakeGlossaryRepository(),
      sessions = sessions,
      labels = SpeakerLabels("Người %d"),
      me = "Tôi",
      rateLimiter = FakeRateLimiter(),
      usageCounter = usage,
      clock = clock,
      tokenBudget = budget,
    )
  }

  private fun ok(text: String) =
    MockResponse().setBody("""{"choices":[{"message":{"content":"$text"}}]}""")

  private fun detail(vararg turns: Pair<Int, String>) =
    SessionDetail(
      SessionSummary(1, "t", 0, 60, 0, 0),
      turns.mapIndexed { i, (s, t) -> TranscriptSegment(i + 1L, 1, s, i * 1000L, t, null, null) },
    )

  private fun failure(r: SummarizeResult) = (r as SummarizeResult.Failure).reason

  @Test
  fun requestHasSpeakerNamesTranscriptAndGlossary() = runBlocking {
    val sessions = FakeSessionRepository.empty()
    val id = sessions.startSession(0)
    sessions.saveSpeaker(id, 0, SpeakerInfo(name = "An"))
    sessions.saveSpeaker(id, 1, SpeakerInfo(name = "Bình"))
    sessions.saveSpeaker(id, 2, SpeakerInfo(name = "Chi"))
    val s = summarizer(sessions)
    server.enqueue(ok("tóm tắt"))
    val d =
      detail(0 to "We deploy on Friday", 1 to "Ok, rollback if it fails", 2 to "Agreed").let {
        it.copy(summary = it.summary.copy(id = id))
      }
    assertEquals(SummarizeResult.Success("tóm tắt"), s.summarize(d))
    val body = server.takeRequest().body.readUtf8()
    for (needle in listOf("An: We deploy", "Bình: Ok", "Chi: Agreed", "deploy → triển khai")) {
      assertTrue(body.contains(needle), needle)
    }
  }

  @Test
  fun longTranscriptIsSummarisedInPartsThenCombined() = runBlocking {
    val s = summarizer(budget = 10) // 40 chars a part
    repeat(3) { server.enqueue(ok("phần ${it + 1}")) }
    server.enqueue(ok("tổng hợp"))
    val d = detail(0 to "a".repeat(30), 0 to "b".repeat(30), 0 to "c".repeat(30))
    assertEquals(SummarizeResult.Success("tổng hợp"), s.summarize(d))
    assertEquals(4, server.requestCount)
    repeat(3) { server.takeRequest() }
    val combine = server.takeRequest().body.readUtf8()
    assertTrue(combine.contains("phần 1") && combine.contains("phần 3"))
  }

  @Test
  fun failedPartGivesPartialAndNoCombineCall() = runBlocking {
    val s = summarizer(budget = 10)
    server.enqueue(ok("phần 1"))
    server.enqueue(MockResponse().setResponseCode(500))
    server.enqueue(MockResponse().setResponseCode(500))
    val d = detail(0 to "a".repeat(30), 0 to "b".repeat(30), 0 to "c".repeat(30))
    assertEquals(SummaryFailure.PARTIAL, failure(s.summarize(d)))
    assertEquals(3, server.requestCount)
  }

  @Test
  fun noKeyMakesNoRequest() = runBlocking {
    assertEquals(
      SummaryFailure.NO_KEY,
      failure(summarizer(withKey = false).summarize(detail(0 to "hi there"))),
    )
    assertEquals(0, server.requestCount)
  }

  @Test
  fun http429IsNoCallsLeft() = runBlocking {
    server.enqueue(MockResponse().setResponseCode(429))
    assertEquals(
      SummaryFailure.NO_CALLS_LEFT,
      failure(summarizer().summarize(detail(0 to "hi there"))),
    )
  }

  @Test
  fun connectionErrorIsNoNetwork() = runBlocking {
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
    assertEquals(
      SummaryFailure.NO_NETWORK,
      failure(summarizer().summarize(detail(0 to "hi there"))),
    )
  }

  @Test
  fun serverErrorOnBothModelsIsApiError() = runBlocking {
    server.enqueue(MockResponse().setResponseCode(503))
    server.enqueue(MockResponse().setResponseCode(503))
    assertEquals(SummaryFailure.API_ERROR, failure(summarizer().summarize(detail(0 to "hi there"))))
    assertEquals(2, server.requestCount)
  }

  @Test
  fun dailyCapReachedMakesNoRequest() = runBlocking {
    val usage = FakeUsageCounter(dailyCap = 1)
    usage.record(clock.instant())
    assertEquals(
      SummaryFailure.NO_CALLS_LEFT,
      failure(summarizer(usage = usage).summarize(detail(0 to "hi there"))),
    )
    assertEquals(0, server.requestCount)
  }
}
