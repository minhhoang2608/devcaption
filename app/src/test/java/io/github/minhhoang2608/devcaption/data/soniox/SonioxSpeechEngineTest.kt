package io.github.minhhoang2608.devcaption.data.soniox

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.fake.RawKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.ByteString
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

@Timeout(30)
class SonioxSpeechEngineTest {
  private val key = "sx-test-secret-key"
  private lateinit var server: MockWebServer
  private val received = LinkedBlockingQueue<Any>() // String, ByteString or Int (close code)
  private val serverSocketFuture = java.util.concurrent.CompletableFuture<WebSocket>()

  private val serverListener =
    object : WebSocketListener() {
      override fun onOpen(webSocket: WebSocket, response: Response) {
        serverSocketFuture.complete(webSocket)
      }

      override fun onMessage(webSocket: WebSocket, text: String) {
        received.add(text)
      }

      override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
        received.add(bytes)
      }

      override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        received.add(code)
        webSocket.close(code, null)
      }
    }

  @BeforeEach
  fun setUp() {
    server = MockWebServer().also { it.start() }
  }

  @AfterEach
  fun tearDown() {
    server.shutdown()
  }

  private fun engine(
    keys: KeyStore = InMemoryKeyStore(mapOf(KeyService.SONIOX to key)),
    terms: List<String> = emptyList(),
    context: kotlin.coroutines.CoroutineContext = kotlin.coroutines.EmptyCoroutineContext,
    interval: Long = 8_000,
  ) =
    SonioxSpeechEngine(
      OkHttpClient(),
      keys,
      server.url("/transcribe-websocket").toString(),
      terms = { terms },
      keepAliveIntervalMs = interval,
      timerContext = context,
    )

  private fun enqueueUpgrade() = server.enqueue(MockResponse().withWebSocketUpgrade(serverListener))

  private fun next(): Any = received.poll(5, TimeUnit.SECONDS) ?: error("no server message")

  private fun serverSend(text: String) = serverSocketFuture.get(5, TimeUnit.SECONDS).send(text)

  @Test
  fun startMessageAndBearerHeader() = runTest {
    enqueueUpgrade()
    engine(terms = listOf("Kubernetes", " ", "Kubernetes", "OAuth"))
      .events(flow { awaitCancellation() })
      .test(timeout = 10.seconds) {
        val req = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("Bearer $key", req.getHeader("Authorization"))
        assertFalse(req.requestUrl.toString().contains(key))
        val first = next() as String
        val json = Json.parseToJsonElement(first).jsonObject
        assertEquals(SONIOX_RT_MODEL, json["model"]!!.jsonPrimitive.content)
        assertEquals("pcm_s16le", json["audio_format"]!!.jsonPrimitive.content)
        assertEquals("16000", json["sample_rate"]!!.jsonPrimitive.content)
        assertEquals("1", json["num_channels"]!!.jsonPrimitive.content)
        assertEquals("true", json["enable_speaker_diarization"]!!.jsonPrimitive.content)
        assertEquals(
          listOf("en"),
          json["language_hints"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertFalse(json.containsKey("api_key"))
        assertEquals(
          listOf("Kubernetes", "OAuth"),
          json["context"]!!.jsonObject["terms"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        cancelAndIgnoreRemainingEvents()
      }
  }

  @Test
  fun interimThenFinal() = runTest {
    enqueueUpgrade()
    engine().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSend(
        """{"tokens":[{"text":"Can we move the release","is_final":false,"speaker":"1"}]}"""
      )
      serverSend(
        """{"tokens":[{"text":"Can we move the release","is_final":true,"speaker":"1"},""" +
          """{"text":" to Thursday?","is_final":true,"speaker":"1"}]}"""
      )
      assertEquals(SpeechEvent.Interim("Can we move the release", 0), awaitItem())
      assertEquals(SpeechEvent.Final("Can we move the release to Thursday?", 0), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun speakersMapInOrderOfAppearance() = runTest {
    enqueueUpgrade()
    engine().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSend("""{"tokens":[{"text":"Hi.","is_final":true,"speaker":"2"}]}""")
      serverSend("""{"tokens":[{"text":"Yes.","is_final":true,"speaker":"1"}]}""")
      assertEquals(SpeechEvent.Final("Hi.", 0), awaitItem())
      assertEquals(SpeechEvent.Final("Yes.", 1), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun framesInOrderThenEmptyTextFrameAndFinished() = runTest {
    enqueueUpgrade()
    val frames = List(3) { i -> ByteArray(3200) { (it + i).toByte() } }
    engine().events(frames.asFlow()).test(timeout = 10.seconds) {
      assertTrue(next() is String) // start message
      frames.forEach { f -> assertEquals(ByteString.of(*f), next()) }
      assertEquals("", next())
      serverSend("""{"tokens":[{"text":"Tail","is_final":true,"speaker":"1"}]}""")
      serverSend("""{"tokens":[],"finished":true}""")
      assertEquals(SpeechEvent.Interim("Tail", 0), awaitItem())
      assertEquals(SpeechEvent.Final("Tail", 0), awaitItem())
      awaitComplete()
    }
  }

  @Test
  fun cancellingCollectorClosesSocket() = runTest {
    enqueueUpgrade()
    engine().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      next()
      cancelAndIgnoreRemainingEvents()
    }
    // Client cancel: the server socket sees the connection go away.
    val deadline = System.currentTimeMillis() + 5_000
    var gone = false
    while (!gone && System.currentTimeMillis() < deadline) {
      gone = !serverSocketFuture.get().send("ping-after-cancel") || received.isNotEmpty()
      Thread.sleep(50)
    }
    assertTrue(gone || received.isEmpty())
  }

  @Test
  fun closeSendsEmptyFrameAndLaterEventsAreEmpty() = runTest {
    enqueueUpgrade()
    val e = engine()
    e.events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      assertTrue(next() is String)
      e.close()
      assertEquals("", next())
      assertEquals(1000, next())
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(emptyList<SpeechEvent>(), e.events(emptyFlow()).toList())
  }

  @Test
  fun idleAudioSendsKeepAliveOnVirtualTime() {
    enqueueUpgrade()
    val scheduler = TestCoroutineScheduler()
    val pumping = java.util.concurrent.atomic.AtomicBoolean(true)
    val pump = thread {
      while (pumping.get()) {
        scheduler.runCurrent()
        Thread.sleep(5)
      }
    }
    try {
      runBlocking {
        engine(context = StandardTestDispatcher(scheduler), interval = 8_000)
          .events(flow { awaitCancellation() })
          .test(timeout = 10.seconds) {
            server.takeRequest(5, TimeUnit.SECONDS)
            serverSocketFuture.get(5, TimeUnit.SECONDS)
            assertTrue(next() is String)
            var message: Any? = null
            var steps = 0
            while (message == null && steps++ < 40) {
              scheduler.advanceTimeBy(8_000)
              scheduler.runCurrent()
              message = received.poll(100, TimeUnit.MILLISECONDS)
            }
            assertEquals("""{"type":"keepalive"}""", message)
            cancelAndIgnoreRemainingEvents()
          }
      }
    } finally {
      pumping.set(false)
      pump.join()
    }
  }

  @ParameterizedTest
  @CsvSource("401,AuthRejected", "403,AuthRejected", "402,QuotaExhausted", "503,Network")
  fun httpUpgradeFailureMaps(code: Int, kind: SpeechFailureKind) = runTest {
    server.enqueue(MockResponse().setResponseCode(code))
    engine().events(emptyFlow()).test(timeout = 10.seconds) {
      val failed = awaitItem() as SpeechEvent.Failed
      assertEquals(kind, failed.kind)
      assertFalse(failed.reason.contains(key))
      awaitComplete()
    }
    assertEquals(1, server.requestCount)
  }

  @Test
  fun inSocketErrorsMap() = runTest {
    enqueueUpgrade()
    engine().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSend(
        """{"tokens":[],"error_code":402,"error_type":"organization_balance_exhausted","error_message":"x"}"""
      )
      assertEquals(SpeechFailureKind.QuotaExhausted, (awaitItem() as SpeechEvent.Failed).kind)
      awaitComplete()
    }
  }

  @Test
  fun inSocketUnauthenticatedMaps() = runTest {
    enqueueUpgrade()
    engine().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSend("""{"tokens":[],"error_code":401,"error_type":"unauthenticated"}""")
      assertEquals(SpeechFailureKind.AuthRejected, (awaitItem() as SpeechEvent.Failed).kind)
      awaitComplete()
    }
  }

  @Test
  fun droppedSocketYieldsOneNetworkFailure() = runTest {
    enqueueUpgrade()
    engine().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1011, "boom")
      val failed = awaitItem() as SpeechEvent.Failed
      assertEquals(SpeechFailureKind.Network, failed.kind)
      assertTrue(failed.retryable)
      awaitComplete()
    }
    assertEquals(1, server.requestCount)
  }

  @Test
  fun missingKeyFailsWithoutRequest() = runTest {
    engine(keys = InMemoryKeyStore()).events(emptyFlow()).test(timeout = 10.seconds) {
      assertEquals(
        SpeechEvent.Failed("Soniox API key missing", SpeechFailureKind.AuthRejected),
        awaitItem(),
      )
      awaitComplete()
    }
    assertEquals(0, server.requestCount)
  }

  @ParameterizedTest
  @ValueSource(ints = [1000, 1001])
  fun serverNormalCloseWhileAudioRunsYieldsRetryableFailure(code: Int) = runTest {
    enqueueUpgrade()
    engine().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(code, null)
      val failed = awaitItem() as SpeechEvent.Failed
      assertEquals(SpeechFailureKind.Network, failed.kind)
      assertTrue(failed.retryable)
      awaitComplete()
    }
  }

  @Test
  fun closeCalledThenServerCloses1000YieldsNoFailure() = runTest {
    enqueueUpgrade()
    val e = engine()
    e.events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      assertTrue(next() is String) // start message: the socket is open and stored
      e.close()
      assertEquals("", next()) // end-of-audio frame sent by close()
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1000, null)
      // Any Failed here would make awaitComplete throw on the unexpected item.
      awaitComplete()
    }
  }

  @Test
  fun audioCompletedThenFinishedAndServerClose1000EndsCleanly() = runTest {
    enqueueUpgrade()
    engine().events(flowOf(ByteArray(3200))).test(timeout = 10.seconds) {
      assertTrue(next() is String)
      assertTrue(next() is ByteString)
      assertEquals("", next())
      serverSend("""{"tokens":[],"finished":true}""")
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1000, null)
      awaitComplete()
    }
  }

  @Test
  fun closeFailureMapsNormalCodesByWhetherTheCloseWasAskedFor() {
    val e = engine()
    for (code in listOf(1000, 1001, 1005)) {
      assertNull(e.closeFailure(code, unexpected = false), "$code expected")
      assertNotNull(e.closeFailure(code, unexpected = true), "$code unexpected")
    }
  }

  @ParameterizedTest
  @ValueSource(strings = ["sx-\u200Bkey-secret", "sx-key\nsecret", "sx-key\u0001secret"])
  fun badHeaderCharacterFailsAsAuthRejectedWithoutRequest(bad: String) = runTest {
    val keys = RawKeyStore(mapOf(KeyService.SONIOX to bad))
    engine(keys = keys).events(emptyFlow()).test(timeout = 10.seconds) {
      val failed = awaitItem() as SpeechEvent.Failed
      assertEquals(SpeechFailureKind.AuthRejected, failed.kind)
      assertFalse(failed.reason.contains("secret"))
      awaitComplete()
    }
    assertEquals(0, server.requestCount)
  }
}
