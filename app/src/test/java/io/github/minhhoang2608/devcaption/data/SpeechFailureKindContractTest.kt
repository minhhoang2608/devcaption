package io.github.minhhoang2608.devcaption.data

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.deepgram.DeepgramSocket
import io.github.minhhoang2608.devcaption.data.fake.E2eSpeechScenario
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.soniox.SonioxSpeechEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/** The failure kinds the E2E fakes emit must be the ones the real engines emit. */
@Timeout(30)
class SpeechFailureKindContractTest {
  private val dgKey = "dg-secret-contract-key"
  private val sxKey = "sx-secret-contract-key"
  private lateinit var server: MockWebServer

  @BeforeEach
  fun setUp() {
    server = MockWebServer().also { it.start() }
  }

  @AfterEach
  fun tearDown() {
    server.shutdown()
  }

  private fun deepgram(
    keys: InMemoryKeyStore = InMemoryKeyStore(mapOf(KeyService.DEEPGRAM to dgKey))
  ) = DeepgramSocket(OkHttpClient(), keys, server.url("/v1/listen"))

  private fun soniox(keys: InMemoryKeyStore = InMemoryKeyStore(mapOf(KeyService.SONIOX to sxKey))) =
    SonioxSpeechEngine(OkHttpClient(), keys, server.url("/transcribe-websocket").toString())

  private suspend fun failure(engine: SpeechEngine): SpeechEvent.Failed {
    var result: SpeechEvent.Failed? = null
    engine.events(emptyFlow()).test(timeout = 10.seconds) {
      result = awaitItem() as SpeechEvent.Failed
      awaitComplete()
    }
    return result!!
  }

  @ParameterizedTest
  @CsvSource("401,AuthRejected", "403,AuthRejected", "402,QuotaExhausted")
  fun bothRealEnginesMapHandshakeStatusTheSame(code: Int, kind: SpeechFailureKind) = runTest {
    server.enqueue(MockResponse().setResponseCode(code))
    val dg = failure(deepgram())
    server.enqueue(MockResponse().setResponseCode(code))
    val sx = failure(soniox())
    assertEquals(kind, dg.kind)
    assertEquals(kind, sx.kind)
    for (reason in listOf(dg.reason, sx.reason)) {
      assertFalse(reason.contains(dgKey))
      assertFalse(reason.contains(sxKey))
    }
  }

  @Test
  fun missingKeyIsAuthRejectedForBoth() = runTest {
    assertEquals(SpeechFailureKind.AuthRejected, failure(deepgram(InMemoryKeyStore())).kind)
    assertEquals(SpeechFailureKind.AuthRejected, failure(soniox(InMemoryKeyStore())).kind)
  }

  @Test
  fun scenarioFakesEmitTheKindsOfTheRealEngines() {
    val quota =
      E2eSpeechScenario.QUOTA_SCRIPT.map { it.event }
        .filterIsInstance<SpeechEvent.Failed>()
        .single()
    assertEquals(SpeechFailureKind.QuotaExhausted, quota.kind)
    val drop =
      E2eSpeechScenario.DROP_SCRIPT.map { it.event }.filterIsInstance<SpeechEvent.Failed>().single()
    assertEquals(SpeechFailureKind.Network, drop.kind)
    assertFalse(quota.reason.contains("sk-"))
  }
}
