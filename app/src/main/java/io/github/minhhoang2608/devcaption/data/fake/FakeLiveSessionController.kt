package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** In-memory state machine for UI work and E2E. Calls that don't fit the state are no-ops. */
class FakeLiveSessionController(
  private val scope: CoroutineScope,
  private val script: List<Caption> = DEFAULT_CAPTIONS,
  private val captionIntervalSec: Int = 2,
  private val durationFor: (Long) -> Int = { 0 },
) : LiveSessionController {
  private val _state = MutableStateFlow(ListenState.Idle)
  private val _elapsed = MutableStateFlow(0)
  private val _level = MutableStateFlow(0f)
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())
  private val _selfSpeaking = MutableStateFlow(false)
  private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected)
  private val _usingOffline = MutableStateFlow(false)
  private val _offlineReason = MutableStateFlow<LiveWarning?>(null)
  private val _engine = MutableStateFlow(ActiveSpeechEngine.DEEPGRAM)
  private val _speechError = MutableStateFlow<SpeechUnavailable?>(null)
  private val _sessionNumber = MutableStateFlow(0)
  private val _continuedSessionId = MutableStateFlow<Long?>(null)
  private var ticker: Job? = null
  private var next = 0

  override val state: StateFlow<ListenState> = _state
  override val elapsedSeconds: StateFlow<Int> = _elapsed
  override val audioLevel: StateFlow<Float> = _level
  override val captions: StateFlow<List<Caption>> = _captions
  private val _items = MutableStateFlow<List<LiveCaptionItem>>(emptyList())
  override val captionItems: StateFlow<List<LiveCaptionItem>> = _items.asStateFlow()

  /** The fake never hides captions, so there is nothing to show again. */
  override fun showHidden(connection: Int, speakerIndex: Int) = Unit

  override val sessionNumber: StateFlow<Int> = _sessionNumber
  override val continuedSessionId: StateFlow<Long?> = _continuedSessionId

  override val selfSpeaking: StateFlow<Boolean> = _selfSpeaking

  override fun setSelfSpeaking(active: Boolean) {
    if (_state.value != ListenState.Listening) return
    _selfSpeaking.value = active
    _level.value = if (active) 0f else LEVEL
  }

  override val connection: StateFlow<ConnectionState> = _connection
  override val usingOffline: StateFlow<Boolean> = _usingOffline
  override val offlineReason: StateFlow<LiveWarning?> = _offlineReason

  /** Scripted drop: Connected → Reconnecting(1), then the attempt counter increments. */
  fun simulateDisconnect() {
    if (_state.value == ListenState.Idle) return
    val current = _connection.value
    _connection.value =
      if (current is ConnectionState.Reconnecting) {
        ConnectionState.Reconnecting(current.attempt + 1)
      } else {
        ConnectionState.Reconnecting(1)
      }
  }

  fun simulateReconnected() {
    _connection.value = ConnectionState.Connected
  }

  fun setUsingOffline(value: Boolean, reason: LiveWarning? = null) {
    _usingOffline.value = value
    _offlineReason.value = reason.takeIf { value }
  }

  override val activeEngine: StateFlow<ActiveSpeechEngine> = _engine
  override val speechError: StateFlow<SpeechUnavailable?> = _speechError

  /** Scripting hook: the session moves to [engine]; captions stay as they are. */
  fun switchTo(engine: ActiveSpeechEngine) {
    _engine.value = engine
  }

  /** Scripting hook: show (or clear with null) a speech-engine error. */
  fun failSpeech(error: SpeechUnavailable?) {
    _speechError.value = error
    if (error != null) stop()
  }

  override fun clearSpeechError(service: KeyService) {
    val error = _speechError.value ?: return
    if (_state.value != ListenState.Idle) return
    val engineService =
      if (error.engine == ActiveSpeechEngine.SONIOX) KeyService.SONIOX else KeyService.DEEPGRAM
    if (engineService == service) _speechError.value = null
  }

  override fun start() {
    if (_state.value != ListenState.Idle) return
    begin(null, 0)
  }

  override fun continueSession(sessionId: Long) {
    if (_state.value != ListenState.Idle) return
    begin(sessionId, durationFor(sessionId))
  }

  private fun begin(continued: Long?, elapsed: Int) {
    _elapsed.value = elapsed
    _captions.value = emptyList()
    _items.value = emptyList()
    next = 0
    _continuedSessionId.value = continued
    _sessionNumber.value += 1
    _state.value = ListenState.Listening
    _level.value = LEVEL
    _connection.value = ConnectionState.Connected
    _usingOffline.value = false
    _offlineReason.value = null
    _engine.value = ActiveSpeechEngine.DEEPGRAM
    _speechError.value = null
    launchTicker()
  }

  override fun pause() {
    if (_state.value != ListenState.Listening) return
    ticker?.cancel()
    _selfSpeaking.value = false
    _state.value = ListenState.Paused
    _level.value = 0f
  }

  override fun resume() {
    if (_state.value != ListenState.Paused) return
    _state.value = ListenState.Listening
    _level.value = LEVEL
    launchTicker()
  }

  override fun stop() {
    ticker?.cancel()
    _selfSpeaking.value = false
    _state.value = ListenState.Idle
    _level.value = 0f
    _connection.value = ConnectionState.Connected
    _usingOffline.value = false
    _offlineReason.value = null
  }

  private fun launchTicker() {
    ticker?.cancel()
    ticker =
      scope.launch {
        while (true) {
          delay(1000)
          _elapsed.value += 1
          if (_elapsed.value % captionIntervalSec == 0 && next < script.size) {
            _captions.value = _captions.value + script[next++]
            _items.value = _captions.value.map { LiveCaptionItem.Card(it) }
          }
        }
      }
  }

  companion object {
    private const val LEVEL = 0.6f

    val DEFAULT_CAPTIONS =
      listOf(
        Caption(
          1,
          0,
          "Can we move the release to Thursday?",
          "Chúng ta dời bản phát hành sang thứ Năm được không?",
          CaptionSource.Online,
          false,
        ),
        Caption(
          2,
          1,
          "Sure, Thursday works for me.",
          "Được, thứ Năm thì tôi ổn.",
          CaptionSource.Online,
          false,
        ),
      )
  }
}
