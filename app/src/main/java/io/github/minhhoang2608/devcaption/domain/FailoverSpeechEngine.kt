package io.github.minhhoang2608.devcaption.domain

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/**
 * Picks the speech engine by [source] and, in [SpeechSource.AUTO], switches from Deepgram to Soniox
 * mid-session when Deepgram reports a non-retryable failure (rejected key or no credit). The audio
 * flow and the downstream event flow are shared across the switch, so the session is never
 * restarted. Network failures stay with the [ReconnectingSpeechEngine] wrapped around each engine.
 * There is no way back to Deepgram: build a new instance per session.
 */
class FailoverSpeechEngine(
  private val source: SpeechSource,
  private val deepgram: () -> SpeechEngine,
  private val soniox: () -> SpeechEngine,
  private val hasKey: suspend (KeyService) -> Boolean,
  private val backoffMs: List<Long> = listOf(1_000, 2_000, 4_000, 8_000),
) : SpeechEngine {
  private val _activeEngine =
    MutableStateFlow(
      if (source == SpeechSource.SONIOX) ActiveSpeechEngine.SONIOX else ActiveSpeechEngine.DEEPGRAM
    )
  val activeEngine: StateFlow<ActiveSpeechEngine> = _activeEngine

  private val _speechError = MutableStateFlow<SpeechUnavailable?>(null)
  val speechError: StateFlow<SpeechUnavailable?> = _speechError

  private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected)
  val connection: StateFlow<ConnectionState> = _connection

  @Volatile private var current: ReconnectingSpeechEngine? = null
  @Volatile private var closed = false

  override fun events(audio: Flow<ByteArray>): Flow<SpeechEvent> = channelFlow {
    val shared =
      MutableSharedFlow<ByteArray?>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
      )
    val audioEnded = AtomicBoolean(false)
    val audioJob = launch {
      audio.collect { shared.tryEmit(it) }
      audioEnded.set(true)
      shared.tryEmit(null)
    }
    try {
      var engine =
        if (source == SpeechSource.SONIOX) ActiveSpeechEngine.SONIOX
        else ActiveSpeechEngine.DEEPGRAM
      var switched = false
      while (!closed && !audioEnded.get()) {
        if (
          engine == ActiveSpeechEngine.DEEPGRAM &&
            source == SpeechSource.AUTO &&
            !hasKey(KeyService.DEEPGRAM)
        ) {
          // A missing Deepgram key counts as unusable: continue on Soniox.
          engine = ActiveSpeechEngine.SONIOX
        }
        val service =
          if (engine == ActiveSpeechEngine.SONIOX) KeyService.SONIOX else KeyService.DEEPGRAM
        if (!hasKey(service)) {
          fail(engine, SpeechUnavailableCause.NoKey)
          send(SpeechEvent.Failed("No API key", SpeechFailureKind.AuthRejected))
          break
        }
        _activeEngine.value = engine
        val inner =
          ReconnectingSpeechEngine(
            if (engine == ActiveSpeechEngine.SONIOX) soniox else deepgram,
            backoffMs,
          )
        current = inner
        _connection.value = ConnectionState.Connected
        val forward: Job = launch { inner.connection.collect { _connection.value = it } }
        var failed: SpeechEvent.Failed? = null
        try {
          inner.events(shared.takeWhile { it != null }.map { it!! }).collect { event ->
            if (event is SpeechEvent.Failed) {
              failed = event
            } else {
              if (switched) {
                // Soniox numbers speakers on its own: marks of the Deepgram speakers end here.
                switched = false
                send(SpeechEvent.NewConnection)
              }
              send(event)
            }
          }
        } finally {
          forward.cancel()
          inner.close()
        }
        val failure = failed ?: break
        if (
          engine == ActiveSpeechEngine.DEEPGRAM &&
            failure.kind == SpeechFailureKind.QuotaExhausted &&
            !hasKey(KeyService.SONIOX)
        ) {
          // Name the real problem (no Deepgram credit), not the missing backup key.
          fail(engine, SpeechUnavailableCause.OutOfCredit, sonioxKeyMissing = true)
          send(failure)
          break
        }
        if (engine == ActiveSpeechEngine.DEEPGRAM && source == SpeechSource.AUTO) {
          // Quota or auth problem: continue on Soniox with the same audio and event flow.
          engine = ActiveSpeechEngine.SONIOX
          switched = true
          continue
        }
        fail(engine, causeOf(failure.kind))
        send(failure)
        break
      }
    } finally {
      audioJob.cancel()
      current?.close()
    }
  }

  private fun fail(
    engine: ActiveSpeechEngine,
    cause: SpeechUnavailableCause,
    sonioxKeyMissing: Boolean = false,
  ) {
    _speechError.value = SpeechUnavailable(engine, cause, sonioxKeyMissing)
  }

  private fun causeOf(kind: SpeechFailureKind) =
    if (kind == SpeechFailureKind.QuotaExhausted) SpeechUnavailableCause.OutOfCredit
    else SpeechUnavailableCause.Invalid

  override fun keepAlive() {
    current?.keepAlive()
  }

  override fun close() {
    closed = true
    current?.close()
  }
}
