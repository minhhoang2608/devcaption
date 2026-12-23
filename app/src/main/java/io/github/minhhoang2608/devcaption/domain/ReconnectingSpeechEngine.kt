package io.github.minhhoang2608.devcaption.domain

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch

/**
 * Decorates a [SpeechEngine] with automatic reconnects. A retryable [SpeechEvent.Failed] closes the
 * inner engine, waits for the next [backoffMs] step (the last one repeats forever) and opens a new
 * engine from [factory]. Audio produced while disconnected is dropped, not queued. Non-retryable
 * failures are passed on and end the flow.
 */
class ReconnectingSpeechEngine(
  private val factory: () -> SpeechEngine,
  private val backoffMs: List<Long> = listOf(1_000, 2_000, 4_000, 8_000),
) : SpeechEngine {
  private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected)
  val connection: StateFlow<ConnectionState> = _connection

  @Volatile private var current: SpeechEngine? = null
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
    var attempt = 0
    var opened = 0
    try {
      while (!closed && !audioEnded.get()) {
        val inner = factory()
        current = inner
        var retry = false
        var first = true
        inner
          .events(shared.takeWhile { it != null }.map { it!! })
          .transformWhile { event ->
            emit(event)
            !(event is SpeechEvent.Failed)
          }
          .collect { event ->
            if (event is SpeechEvent.Failed) {
              if (event.retryable) retry = true else send(event)
            } else {
              if (first) {
                first = false
                attempt = 0
                _connection.value = ConnectionState.Connected
                // Not before the very first connection: only later ones are "new".
                if (opened++ > 0) send(SpeechEvent.NewConnection)
              }
              send(event)
            }
          }
        inner.close()
        if (!retry || closed || audioEnded.get()) break
        attempt++
        _connection.value = ConnectionState.Reconnecting(attempt)
        delay(backoffMs[minOf(attempt - 1, backoffMs.lastIndex)])
      }
    } finally {
      audioJob.cancel()
      current?.close()
    }
  }

  override fun keepAlive() {
    current?.keepAlive()
  }

  override fun close() {
    closed = true
    current?.close()
  }
}
