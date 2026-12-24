package io.github.minhhoang2608.devcaption.data.soniox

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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.toByteString

const val SONIOX_RT_URL = "https://stt-rt.soniox.com/transcribe-websocket"

/** Single place for the model id: Soniox retires old ids (stt-rt-v5 goes away on 2026-12-15). */
const val SONIOX_RT_MODEL = "stt-rt-v6"

private const val MAX_TERMS = 100

/**
 * Soniox real-time streaming over a WebSocket (backup for Deepgram). Never retries: a lost
 * connection, rejected key or empty balance is a single [SpeechEvent.Failed].
 *
 * Not wired into `AppContainer` yet, so the E2E build can never open this socket; choosing the
 * engine is the job of the fallback ticket.
 */
class SonioxSpeechEngine(
  private val client: OkHttpClient,
  private val keyStore: KeyStore,
  private val url: String = SONIOX_RT_URL,
  private val terms: suspend () -> List<String> = { emptyList() },
  private val keepAliveIntervalMs: Long = 8_000,
  private val timerContext: CoroutineContext = EmptyCoroutineContext,
) : SpeechEngine {
  @Volatile private var closed = false
  @Volatile private var active: WebSocket? = null

  override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> {
    if (closed) return emptyFlow()
    return callbackFlow {
      // The key lives only in this local request; no field, URL or log ever holds it.
      val key = keyStore.read(KeyService.SONIOX)
      if (key.isNullOrBlank()) {
        trySend(SpeechEvent.Failed("Soniox API key missing", SpeechFailureKind.AuthRejected))
        close()
        return@callbackFlow
      }
      val request =
        try {
          Request.Builder().url(url).header("Authorization", "Bearer $key").build()
        } catch (_: IllegalArgumentException) {
          // A key OkHttp refuses as a header value; its message would quote the key.
          trySend(SpeechEvent.Failed("Soniox API key invalid", SpeechFailureKind.AuthRejected))
          close()
          return@callbackFlow
        }
      val startMessage = startMessage(terms())
      val assembler = SonioxTranscriptAssembler()
      val done = AtomicBoolean(false)
      // Set once our audio ended; a normal close before that was not asked for by the app.
      val audioDone = AtomicBoolean(false)
      fun unexpected() = !audioDone.get() && !closed
      fun finish(failure: SpeechEvent.Failed?) {
        if (!done.compareAndSet(false, true)) return
        if (failure != null) trySend(failure)
        close()
      }
      val listener =
        object : WebSocketListener() {
          override fun onMessage(webSocket: WebSocket, text: String) {
            if (done.get()) return
            val out = assembler.accept(text)
            out.events.forEach { trySend(it) }
            if (out.failure != null) {
              finish(out.failure)
              webSocket.cancel()
            } else if (out.finished) {
              finish(null)
              webSocket.close(1000, null)
            }
          }

          override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(code.takeIf { it in 1000..4999 && it != 1005 } ?: 1000, null)
            finish(closeFailure(code, unexpected()))
          }

          override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            finish(closeFailure(code, unexpected()))
          }

          override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val code = response?.code
            val kind = failureKind(code, null)
            finish(
              SpeechEvent.Failed(
                if (code != null) "Soniox rejected the connection (HTTP $code)"
                else "Soniox connection lost",
                kind,
              )
            )
          }
        }
      val ws = client.newWebSocket(request, listener)
      active = ws
      if (closed) ws.cancel()
      ws.send(startMessage)

      val frames = AtomicLong(0)
      val producer = launch {
        try {
          audio.collect {
            ws.send(it.toByteString())
            frames.incrementAndGet()
          }
          audioDone.set(true)
          ws.send("") // end of audio; keep reading until `finished`
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          finish(SpeechEvent.Failed("Soniox audio stream failed"))
        }
      }
      val ticker =
        launch(timerContext) {
          var last = -1L
          while (true) {
            delay(keepAliveIntervalMs)
            val now = frames.get()
            if (now == last) ws.send("""{"type":"keepalive"}""")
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

  override fun close() {
    closed = true
    active?.let {
      it.send("")
      it.close(1000, null)
    }
  }

  internal fun closeFailure(code: Int, unexpected: Boolean): SpeechEvent.Failed? =
    when (code) {
      1000,
      1001,
      1005 -> if (unexpected) SpeechEvent.Failed("Soniox closed the connection ($code)") else null
      1008 ->
        SpeechEvent.Failed("Soniox rejected the request (1008)", SpeechFailureKind.AuthRejected)
      else -> SpeechEvent.Failed("Soniox connection closed abnormally ($code)")
    }

  private fun startMessage(glossary: List<String>): String =
    Json.encodeToString(
      kotlinx.serialization.json.JsonObject.serializer(),
      buildJsonObject {
        put("model", SONIOX_RT_MODEL)
        put("audio_format", "pcm_s16le")
        put("sample_rate", 16000)
        put("num_channels", 1)
        put("language_hints", JsonArray(listOf(JsonPrimitive("en"))))
        put("enable_speaker_diarization", true)
        putJsonObject("context") {
          put(
            "terms",
            JsonArray(
              glossary
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_TERMS)
                .map { JsonPrimitive(it) }
            ),
          )
        }
      },
    )
}
