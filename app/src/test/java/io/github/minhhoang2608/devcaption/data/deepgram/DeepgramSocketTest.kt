package io.github.minhhoang2608.devcaption.data.deepgram

import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.data.fake.RawKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import io.github.minhhoang2608.devcaption.domain.SpeechKeyterms
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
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
import org.junit.jupiter.params.provider.ValueSource

@OptIn(ExperimentalCoroutinesApi::class)
@Timeout(30)
class DeepgramSocketTest {
  private val key = "dg-test-secret-key"
  private lateinit var server: MockWebServer
  private val received = LinkedBlockingQueue<Any>() // String or ByteString or Int (close code)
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

  private fun socket(
    keys: KeyStore = InMemoryKeyStore(mapOf(KeyService.DEEPGRAM to key)),
    keyterms: List<String> = emptyList(),
    context: kotlin.coroutines.CoroutineContext = kotlin.coroutines.EmptyCoroutineContext,
    interval: Long = 8_000,
  ) =
    DeepgramSocket(
      OkHttpClient(),
      keys,
      server.url("/v1/listen"),
      keyterms = { keyterms },
      keepAliveIntervalMs = interval,
      timerContext = context,
    )

  private fun enqueueUpgrade() = server.enqueue(MockResponse().withWebSocketUpgrade(serverListener))

  private fun next(): Any = received.poll(5, TimeUnit.SECONDS) ?: error("no server message")

  @Test
  fun requestHasNova3QueryAndTokenHeader() = runTest {
    enqueueUpgrade()
    socket(keyterms = listOf("Kubernetes", "C++ & Co")).events(emptyFlow()).test(
      timeout = 10.seconds
    ) {
      val req = server.takeRequest(5, TimeUnit.SECONDS)!!
      val url = req.requestUrl!!
      assertEquals("Token $key", req.getHeader("Authorization"))
      assertEquals("/v1/listen", url.encodedPath)
      assertEquals("nova-3", url.queryParameter("model"))
      assertEquals("en", url.queryParameter("language"))
      assertEquals("linear16", url.queryParameter("encoding"))
      assertEquals("16000", url.queryParameter("sample_rate"))
      assertEquals("1", url.queryParameter("channels"))
      for (p in listOf("interim_results", "diarize", "smart_format", "punctuate")) assertEquals(
        "true",
        url.queryParameter(p),
        p,
      )
      assertEquals("300", url.queryParameter("endpointing"))
      assertEquals("1000", url.queryParameter("utterance_end_ms"))
      assertEquals(listOf("Kubernetes", "C++ & Co"), url.queryParameterValues("keyterm"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun builtInNamesGoAsKeytermsWithMultiWordNamesKeptWhole() = runTest {
    enqueueUpgrade()
    socket(keyterms = SpeechKeyterms.select(emptyList())).events(emptyFlow()).test(
      timeout = 10.seconds
    ) {
      val url = server.takeRequest(5, TimeUnit.SECONDS)!!.requestUrl!!
      val terms = url.queryParameterValues("keyterm")
      assertTrue("Claude Code" in terms)
      assertTrue("Jetpack Compose" in terms)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun interimThenFinalWithMajoritySpeaker() = runTest {
    enqueueUpgrade()
    socket().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSocketFuture.get(5, TimeUnit.SECONDS).send(results(false, "Can we move"))
      serverSocketFuture.get(5, TimeUnit.SECONDS).send("""{"type":"Metadata"}""")
      serverSocketFuture.get(5, TimeUnit.SECONDS).send(results(true, "", listOf(0)))
      serverSocketFuture
        .get(5, TimeUnit.SECONDS)
        .send(results(true, "Can we move the release to Thursday?", listOf(1, 1, 0)))
      assertEquals(SpeechEvent.Interim("Can we move"), awaitItem())
      assertEquals(SpeechEvent.Final("Can we move the release to Thursday?", 1), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun pcmFramesArriveUnchangedThenCloseStream() = runTest {
    enqueueUpgrade()
    val frames = List(3) { i -> ByteArray(3200) { (it + i).toByte() } }
    val job = socket().events(frames.asFlow())
    job.test(timeout = 10.seconds) {
      frames.forEach { f -> assertEquals(ByteString.of(*f), next()) }
      assertEquals("""{"type":"CloseStream"}""", next())
      assertEquals(1000, next())
      awaitComplete()
    }
  }

  @Test
  fun idleAudioSendsKeepAliveOnVirtualTime() {
    enqueueUpgrade()
    val scheduler = TestCoroutineScheduler()
    // Cancelling the ticker is dispatched on the test dispatcher, so something has to keep
    // running the scheduler (without moving virtual time) until the flow has been torn down.
    val pumping = java.util.concurrent.atomic.AtomicBoolean(true)
    val pump = thread {
      while (pumping.get()) {
        scheduler.runCurrent()
        Thread.sleep(5)
      }
    }
    try {
      runBlocking {
        socket(context = StandardTestDispatcher(scheduler), interval = 8_000)
          .events(flow { awaitCancellation() })
          .test(timeout = 10.seconds) {
            server.takeRequest(5, TimeUnit.SECONDS)
            serverSocketFuture.get(5, TimeUnit.SECONDS)
            // The ticker needs one tick to take its first frame count, then one idle interval. It
            // starts on another thread, maybe after the first advance, so step until it speaks.
            var message: Any? = null
            var steps = 0
            while (message == null && steps++ < 40) {
              scheduler.advanceTimeBy(8_000)
              scheduler.runCurrent()
              message = received.poll(100, TimeUnit.MILLISECONDS)
            }
            assertEquals("""{"type":"KeepAlive"}""", message)
            cancelAndIgnoreRemainingEvents()
          }
      }
    } finally {
      pumping.set(false)
      pump.join()
    }
  }

  @Test
  fun http401YieldsInvalidKeyFailureWithoutRetry() = runTest {
    server.enqueue(MockResponse().setResponseCode(401))
    socket().events(emptyFlow()).test(timeout = 10.seconds) {
      val failed = awaitItem() as SpeechEvent.Failed
      assertTrue(failed.reason.contains("API key"))
      assertFalse(failed.reason.contains(key))
      assertEquals(SpeechFailureKind.AuthRejected, failed.kind)
      awaitComplete()
    }
    assertEquals(1, server.requestCount)
  }

  @Test
  fun http402YieldsQuotaExhausted() = runTest {
    server.enqueue(MockResponse().setResponseCode(402))
    socket().events(emptyFlow()).test(timeout = 10.seconds) {
      val failed = awaitItem() as SpeechEvent.Failed
      assertEquals(SpeechFailureKind.QuotaExhausted, failed.kind)
      assertFalse(failed.retryable)
      awaitComplete()
    }
  }

  @Test
  fun close1008YieldsAuthRejected() = runTest {
    enqueueUpgrade()
    socket().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1008, "policy")
      assertEquals(SpeechFailureKind.AuthRejected, (awaitItem() as SpeechEvent.Failed).kind)
      awaitComplete()
    }
  }

  @Test
  fun http403YieldsInvalidKeyFailure() = runTest {
    server.enqueue(MockResponse().setResponseCode(403))
    socket().events(emptyFlow()).test(timeout = 10.seconds) {
      val failed = awaitItem() as SpeechEvent.Failed
      assertTrue(failed.reason.contains("API key"))
      assertEquals(SpeechFailureKind.AuthRejected, failed.kind)
      awaitComplete()
    }
  }

  @Test
  fun droppedSocketYieldsOneFailedAndNoReconnect() = runTest {
    enqueueUpgrade()
    socket().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      server.takeRequest(5, TimeUnit.SECONDS)
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1011, "boom")
      val failed = awaitItem() as SpeechEvent.Failed
      assertFalse(failed.reason.contains(key))
      assertEquals(SpeechFailureKind.Network, failed.kind)
      assertTrue(failed.retryable)
      awaitComplete()
    }
    assertEquals(1, server.requestCount)
  }

  @Test
  fun missingKeyYieldsFailedWithoutRequest() = runTest {
    socket(keys = InMemoryKeyStore()).events(emptyFlow()).test(timeout = 10.seconds) {
      assertEquals(
        SpeechEvent.Failed("Deepgram API key missing", SpeechFailureKind.AuthRejected),
        awaitItem(),
      )
      awaitComplete()
    }
    assertEquals(0, server.requestCount)
  }

  @Test
  fun keyNeverInToStringOrFailureReason() = runTest {
    val s = socket()
    assertFalse(s.toString().contains(key))
    server.enqueue(MockResponse().setResponseCode(401))
    val events = s.events(emptyFlow()).toList()
    assertTrue(events.none { it.toString().contains(key) })
  }

  @Test
  fun closedEngineEmitsNothing() = runTest {
    val s = socket()
    s.close()
    assertEquals(emptyList<SpeechEvent>(), s.events(emptyFlow()).toList())
    assertEquals(0, server.requestCount)
  }

  private val keepAliveFrame = """{"type":"KeepAlive"}"""
  private val never = Long.MAX_VALUE / 2

  private fun awaitConnected() {
    server.takeRequest(5, TimeUnit.SECONDS)
    serverSocketFuture.get(5, TimeUnit.SECONDS)
    Thread.sleep(100) // the client stores its socket right after newWebSocket returns
  }

  @Test
  fun keepAliveSendsExactTextFrame() = runTest {
    enqueueUpgrade()
    val s = socket(interval = never)
    s.events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      awaitConnected()
      s.keepAlive()
      val msg = next()
      assertTrue(msg is String)
      assertEquals(keepAliveFrame, msg)
      assertFalse((msg as String).contains(key))
      assertEquals(null, received.poll(200, TimeUnit.MILLISECONDS))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun sixKeepAlivesKeepSocketOpen() = runTest {
    enqueueUpgrade()
    val s = socket(interval = never)
    s.events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      awaitConnected()
      repeat(6) {
        s.keepAlive()
        assertEquals(keepAliveFrame, next())
      }
      assertEquals(null, received.poll(200, TimeUnit.MILLISECONDS))
      expectNoEvents()
      serverSocketFuture.get(5, TimeUnit.SECONDS).send(results(false, "still here"))
      assertEquals(SpeechEvent.Interim("still here"), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun audioAfterKeepAlivesArrivesAsBinaryAndEventsDecode() = runTest {
    enqueueUpgrade()
    val s = socket(interval = never)
    val audio =
      kotlinx.coroutines.channels.Channel<ByteArray>(kotlinx.coroutines.channels.Channel.UNLIMITED)
    val frames = List(2) { i -> ByteArray(3200) { (it + i).toByte() } }
    s.events(audio.consumeAsFlow()).test(timeout = 10.seconds) {
      awaitConnected()
      s.keepAlive()
      s.keepAlive()
      frames.forEach { audio.send(it) }
      assertEquals(keepAliveFrame, next())
      assertEquals(keepAliveFrame, next())
      frames.forEach { f -> assertEquals(ByteString.of(*f), next()) }
      serverSocketFuture.get(5, TimeUnit.SECONDS).send(results(true, "Hello team", listOf(0)))
      assertEquals(SpeechEvent.Final("Hello team", 0), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun keepAliveBeforeConnectIsNoOp() {
    val s = socket(interval = never)
    s.keepAlive()
    assertEquals(0, server.requestCount)
  }

  @Test
  fun keepAliveAfterCloseIsNoOp() = runTest {
    enqueueUpgrade()
    val s = socket(interval = never)
    s.events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      awaitConnected()
      cancelAndIgnoreRemainingEvents()
    }
    s.close()
    s.keepAlive()
    s.keepAlive()
    assertEquals(null, received.poll(300, TimeUnit.MILLISECONDS))
  }

  @Test
  fun keepAliveAfterServerClosedIsNoOp() = runTest {
    enqueueUpgrade()
    val s = socket(interval = never)
    s.events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      awaitConnected()
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1000, null)
      assertEquals(SpeechFailureKind.Network, (awaitItem() as SpeechEvent.Failed).kind)
      awaitComplete()
    }
    s.keepAlive()
  }

  @ParameterizedTest
  @ValueSource(ints = [1000, 1001])
  fun serverNormalCloseWhileAudioRunsYieldsRetryableFailure(code: Int) = runTest {
    enqueueUpgrade()
    socket().events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      awaitConnected()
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
    val s = socket(interval = never)
    s.events(flow { awaitCancellation() }).test(timeout = 10.seconds) {
      awaitConnected()
      s.close()
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1000, null)
      // Any Failed here would make awaitComplete throw on the unexpected item.
      awaitComplete()
    }
  }

  @Test
  fun audioCompletedThenServerCloses1000EndsCleanly() = runTest {
    enqueueUpgrade()
    socket().events(flowOf(ByteArray(3200))).test(timeout = 10.seconds) {
      assertTrue(next() is ByteString)
      assertEquals("""{"type":"CloseStream"}""", next())
      serverSocketFuture.get(5, TimeUnit.SECONDS).close(1000, null)
      awaitComplete()
    }
  }

  @Test
  fun closeFailureMapsNormalCodesByWhetherTheCloseWasAskedFor() {
    val s = socket()
    for (code in listOf(1000, 1001, 1005)) {
      assertNull(s.closeFailure(code, unexpected = false), "$code expected")
      assertNotNull(s.closeFailure(code, unexpected = true), "$code unexpected")
    }
  }

  @ParameterizedTest
  @ValueSource(strings = ["dg-\u200Bkey-secret", "dg-key\nsecret", "dg-key\u0001secret"])
  fun badHeaderCharacterFailsAsAuthRejectedWithoutRequest(bad: String) = runTest {
    val keys = RawKeyStore(mapOf(KeyService.DEEPGRAM to bad))
    socket(keys = keys).events(emptyFlow()).test(timeout = 10.seconds) {
      val failed = awaitItem() as SpeechEvent.Failed
      assertEquals(SpeechFailureKind.AuthRejected, failed.kind)
      assertFalse(failed.reason.contains("secret"))
      awaitComplete()
    }
    assertEquals(0, server.requestCount)
  }
}
