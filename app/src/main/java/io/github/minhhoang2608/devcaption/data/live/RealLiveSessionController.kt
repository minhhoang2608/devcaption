package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.audio.AudioSource
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSession
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.rms
import io.github.minhhoang2608.devcaption.domain.utcDate
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Microphone-backed session. Speech events go through a [LiveSession] that translates finals with
 * [translate]. Captions stay visible after [stop] (the transcript stays on screen) and are cleared
 * on the next [start].
 */
class RealLiveSessionController(
  private val audio: AudioSource,
  private val speech: SpeechEngine,
  internal val translate: TranslateEngine,
  private val launcher: LiveServiceLauncher,
  private val scope: CoroutineScope,
  private val usage: UsageCounter,
  private val clock: Clock,
) : LiveSessionController {
  private val _state = MutableStateFlow(ListenState.Idle)
  private val _elapsed = MutableStateFlow(0)
  private val _level = MutableStateFlow(0f)
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())
  private val _failure = MutableStateFlow<Throwable?>(null)
  private val _selfSpeaking = MutableStateFlow(false)
  private var keepAliveJob: Job? = null
  private var timer: Job? = null
  private var session: Job? = null
  private val flushMutex = Mutex()
  private var pendingSeconds = 0
  private var pendingAt: Instant? = null

  /** Last session failure (null when none); cleared on the next [start]. */
  val failure: StateFlow<Throwable?> = _failure

  override val state: StateFlow<ListenState> = _state
  override val elapsedSeconds: StateFlow<Int> = _elapsed
  override val audioLevel: StateFlow<Float> = _level
  override val captions: StateFlow<List<Caption>> = _captions

  // Reconnect and offline fallback arrive with later tickets; until then the session never drops.
  override val connection: StateFlow<ConnectionState> = MutableStateFlow(ConnectionState.Connected)
  override val usingOffline: StateFlow<Boolean> = MutableStateFlow(false)
  override val activeEngine: StateFlow<ActiveSpeechEngine> =
    MutableStateFlow(ActiveSpeechEngine.DEEPGRAM)
  override val speechError: StateFlow<SpeechUnavailable?> = MutableStateFlow(null)

  override val selfSpeaking: StateFlow<Boolean> = _selfSpeaking

  override fun setSelfSpeaking(active: Boolean) {
    if (_state.value != ListenState.Listening) return
    if (active == _selfSpeaking.value) return
    _selfSpeaking.value = active
    keepAliveJob?.cancel()
    keepAliveJob = null
    if (active) {
      _level.value = 0f
      keepAliveJob =
        scope.launch {
          while (true) {
            delay(KEEP_ALIVE_INTERVAL_MS)
            speech.keepAlive()
          }
        }
    }
  }

  private fun clearSelfSpeaking() {
    _selfSpeaking.value = false
    keepAliveJob?.cancel()
    keepAliveJob = null
  }

  override fun start() {
    if (_state.value != ListenState.Idle) return
    _state.value = ListenState.Listening
    _elapsed.value = 0
    _failure.value = null
    _captions.value = emptyList()
    launcher.startService()
    launchTimer()
    session =
      scope.launch {
        try {
          val events =
            speech.events(
              audio
                .frames()
                .onEach { _level.value = if (isOpen()) rms(it) else 0f }
                .filter { isOpen() }
            )
          coroutineScope {
            val live = LiveSession(events, translate, this)
            live.captions.collect { _captions.value = it }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          // Mic init/read failure or RECORD_AUDIO denied: reset instead of crashing the app.
          _failure.value = e
          stop()
        }
      }
  }

  override fun pause() {
    if (_state.value != ListenState.Listening) return
    clearSelfSpeaking()
    timer?.cancel()
    flushAsync()
    _state.value = ListenState.Paused
    _level.value = 0f
  }

  override fun resume() {
    if (_state.value != ListenState.Paused) return
    _state.value = ListenState.Listening
    launchTimer()
  }

  override fun stop() {
    clearSelfSpeaking()
    timer?.cancel()
    flushAsync()
    session?.cancel()
    timer = null
    session = null
    speech.close()
    _state.value = ListenState.Idle
    _elapsed.value = 0
    _level.value = 0f
    launcher.stopService()
  }

  private fun isOpen() = _state.value == ListenState.Listening && !_selfSpeaking.value

  private fun launchTimer() {
    timer?.cancel()
    timer =
      scope.launch {
        while (true) {
          delay(1000)
          _elapsed.value += 1
          countSecond()
        }
      }
  }

  private suspend fun countSecond() {
    val now = clock.instant()
    val last = pendingAt
    if (last != null && utcDate(last) != utcDate(now)) flush()
    pendingSeconds++
    pendingAt = now
    if (pendingSeconds >= FLUSH_SECONDS) flush()
  }

  private fun flushAsync() {
    if (pendingSeconds > 0) scope.launch { flush() }
  }

  private suspend fun flush() {
    val seconds = pendingSeconds
    val at = pendingAt
    if (seconds <= 0 || at == null) return
    // Reset before the suspend call so a second is never recorded twice.
    pendingSeconds = 0
    pendingAt = null
    try {
      flushMutex.withLock { usage.recordDeepgramSeconds(at, seconds) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      // Usage is an estimate; a storage failure must not end the session.
    }
  }

  private companion object {
    const val KEEP_ALIVE_INTERVAL_MS = 5_000L
    const val FLUSH_SECONDS = 60
  }
}
