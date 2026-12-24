package io.github.minhhoang2608.devcaption.data.deepgram

import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStore
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.toByteString

const val DEEPGRAM_LISTEN_URL = "https://api.deepgram.com/v1/listen"
private const val MAX_KEYTERMS = 100
private const val KEEP_ALIVE_MESSAGE = """{"type":"KeepAlive"}"""

/**
 * Deepgram Nova-3 streaming over a WebSocket. Sends the PCM frames unchanged, reports interim and
 * final results with the majority speaker, and never retries: a lost connection or rejected key is
 * a single [SpeechEvent.Failed] (the fallback ticket decides what to do).
 */
class DeepgramSocket(
  private val client: OkHttpClient,
  private val keyStore: KeyStore,
  private val baseUrl: HttpUrl = DEEPGRAM_LISTEN_URL.toHttpUrl(),
  private val keyterms: suspend () -> List<String> = { emptyList() },
  private val keepAliveIntervalMs: Long = 8_000,
  private val timerContext: CoroutineContext = EmptyCoroutineContext,
) : SpeechEngine {
  @Volatile private var closed = false
  @Volatile private var active: WebSocket? = null

  override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> {
    if (closed) return emptyFlow()
    return callbackFlow {
      // The key lives only in this local request; no field or log ever holds it.
      val key = keyStore.read(KeyService.DEEPGRAM)
      if (key.isNullOrBlank()) {
        trySend(SpeechEvent.Failed("Deepgram API key missing", SpeechFailureKind.AuthRejected))
        close()
        return@callbackFlow
      }
      val request =
        try {
          Request.Builder().url(buildUrl(keyterms())).header("Authorization", "Token $key").build()
        } catch (_: IllegalArgumentException) {
          // A key OkHttp refuses as a header value; its message would quote the key.
          trySend(SpeechEvent.Failed("Deepgram API key invalid", SpeechFailureKind.AuthRejected))
          close()
          return@callbackFlow
        }
      val done = AtomicBoolean(false)
      // Set once our audio ended; a normal close before that was not asked for by the app.
      val audioDone = AtomicBoolean(false)
      fun unexpected() = !audioDone.get() && !closed
      fun finish(failure: String?, kind: SpeechFailureKind = SpeechFailureKind.Network) {
        if (!done.compareAndSet(false, true)) return
        if (failure != null) trySend(SpeechEvent.Failed(failure, kind))
        close()
      }
      val listener =
        object : WebSocketListener() {
          override fun onMessage(webSocket: WebSocket, text: String) {
            DeepgramMessageParser.parse(text)?.let { if (!done.get()) trySend(it) }
          }

          override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(code.takeIf { it in 1000..4999 && it != 1005 } ?: 1000, null)
            finish(
              closeFailure(code, unexpected()),
              if (code == 1008) SpeechFailureKind.AuthRejected else SpeechFailureKind.Network,
            )
          }

          override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            finish(
              closeFailure(code, unexpected()),
              if (code == 1008) SpeechFailureKind.AuthRejected else SpeechFailureKind.Network,
            )
          }

          override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            // close() cancels the socket, which OkHttp reports here; that is not a failure.
            if (closed) return finish(null)
            val code = response?.code
            val kind =
              when (code) {
                401,
                403 -> SpeechFailureKind.AuthRejected
                402 -> SpeechFailureKind.QuotaExhausted
                else -> SpeechFailureKind.Network
              }
            finish(
              when (code) {
                401,
                402,
                403 -> "Deepgram rejected the API key or the account has no credit (HTTP $code)"
                else -> "Deepgram connection lost"
              },
              kind,
            )
          }
        }
      val ws = client.newWebSocket(request, listener)
      active = ws
      if (closed) ws.cancel()

      val frames = AtomicLong(0)
      val producer = launch {
        try {
          audio.collect {
            ws.send(it.toByteString())
            frames.incrementAndGet()
          }
          audioDone.set(true)
          ws.send("""{"type":"CloseStream"}""")
          ws.close(1000, null)
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          finish("Deepgram audio stream failed")
        }
      }
      val ticker =
        launch(timerContext) {
          var last = -1L
          while (true) {
            delay(keepAliveIntervalMs)
            val now = frames.get()
            if (now == last) ws.send(KEEP_ALIVE_MESSAGE)
            last = now
          }
        }
      awaitClose {
        ticker.cancel()
        producer.cancel()
        ws.cancel()
        active = null
      }
    }
  }

  /**
   * Sends a KeepAlive text frame so Deepgram does not close the stream while the controller
   * withholds audio. A no-op before connect and after close; never throws.
   */
  override fun keepAlive() {
    if (closed) return
    runCatching { active?.send(KEEP_ALIVE_MESSAGE) }
  }

  override fun close() {
    closed = true
    active?.cancel()
  }

  internal fun closeFailure(code: Int, unexpected: Boolean): String? =
    when (code) {
      1000,
      1001,
      1005 -> if (unexpected) "Deepgram closed the connection ($code)" else null
      1008 -> "Deepgram rejected the request or API key (1008)"
      else -> "Deepgram connection closed abnormally ($code)"
    }

  private fun buildUrl(terms: List<String>): HttpUrl =
    baseUrl
      .newBuilder()
      .addQueryParameter("model", "nova-3")
      .addQueryParameter("language", "en")
      .addQueryParameter("encoding", "linear16")
      .addQueryParameter("sample_rate", "16000")
      .addQueryParameter("channels", "1")
      .addQueryParameter("interim_results", "true")
      .addQueryParameter("diarize", "true")
      .addQueryParameter("smart_format", "true")
      .addQueryParameter("punctuate", "true")
      .addQueryParameter("endpointing", "300")
      .addQueryParameter("utterance_end_ms", "1000")
      .apply {
        terms
          .filter { it.isNotBlank() }
          .take(MAX_KEYTERMS)
          .forEach { addQueryParameter("keyterm", it) }
      }
      .build()
}
