package io.github.minhhoang2608.devcaption.data.live

import io.github.minhhoang2608.devcaption.data.audio.AudioSource
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionQueue
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.DraftTranslator
import io.github.minhhoang2608.devcaption.domain.FailoverSpeechEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.LatencyLog
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSession
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.LiveTranslator
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.NoDraftTranslator
import io.github.minhhoang2608.devcaption.domain.NoLatencyLog
import io.github.minhhoang2608.devcaption.domain.NoSpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.RateLimiter
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.SpeechEngine
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.domain.SpeechFailureKind
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.rms
import io.github.minhhoang2608.devcaption.domain.takesSlot
import io.github.minhhoang2608.devcaption.domain.utcDate
import io.github.minhhoang2608.devcaption.domain.wallClockOf
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Microphone-backed session. Speech events go through a [LiveSession] that translates finals with
 * [liveTranslator]. Every [start] begins a new session with empty captions, speakers and timer.
 * [continueSession] begins a run that appends to a stored session: the timer goes on from its saved
 * duration and its speaker names come back.
 *
 * [LiveSession] is not thread-safe, so every call into it ([LiveSession.stop], [showHidden]) is
 * posted to [scope], which must be single-threaded.
 */
class RealLiveSessionController(
  private val audio: AudioSource,
  private val speechFactory: () -> SpeechEngine,
  internal val liveTranslator: LiveTranslator,
  private val rateLimiter: RateLimiter,
  private val launcher: LiveServiceLauncher,
  private val scope: CoroutineScope,
  private val usage: UsageCounter,
  private val clock: Clock,
  private val settings: SettingsRepository,
  private val nowMs: () -> Long = { System.nanoTime() / 1_000_000 },
  private val backoffMs: List<Long> = listOf(1_000, 2_000, 4_000, 8_000),
  private val sonioxFactory: () -> SpeechEngine = { UnavailableSpeechEngine },
  private val hasKey: suspend (KeyService) -> Boolean = { true },
  private val speakers: SpeakerDirectory = NoSpeakerDirectory,
  private val latencyLog: LatencyLog = NoLatencyLog,
  private val drafts: DraftTranslator = NoDraftTranslator,
  private val sessions: SessionRepository? = null,
  /** Models the translator skips; the queue must judge the same first model it does. */
  private val unavailable: kotlinx.coroutines.flow.Flow<Set<String>> =
    kotlinx.coroutines.flow.flowOf(emptySet()),
) : LiveSessionController {
  private val _state = MutableStateFlow(ListenState.Idle)
  private val _elapsed = MutableStateFlow(0)
  private val _level = MutableStateFlow(0f)
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())
  private val _allCaptions = MutableStateFlow<List<Caption>>(emptyList())
  private val _items = MutableStateFlow<List<LiveCaptionItem>>(emptyList())
  private val _failure = MutableStateFlow<Throwable?>(null)
  private val _selfSpeaking = MutableStateFlow(false)
  private var keepAliveJob: Job? = null
  private var timer: Job? = null
  private var session: Job? = null
  private var live: LiveSession? = null

  // Every run of the current session, oldest first; their captions are shown one after another.
  private val runs = mutableListOf<LiveSession>()
  private val _sessionNumber = MutableStateFlow(0)
  private val _continuedSessionId = MutableStateFlow<Long?>(null)
  private var captionsJob: Job? = null

  /** What the recorder of one session reads; it outlives [beginSession] of the next session. */
  private class Feed {
    val captions = MutableStateFlow<List<Caption>>(emptyList())
    val done = MutableStateFlow(false)
    var closing = false
  }

  private val feeds = mutableMapOf<Int, Feed>()
  private val flushMutex = Mutex()
  private var pendingSeconds = 0
  private var pendingAt: Instant? = null
  private var pendingEngine: ActiveSpeechEngine? = null
  private var current: FailoverSpeechEngine? = null
  private val _activeEngine = MutableStateFlow(ActiveSpeechEngine.DEEPGRAM)
  private val _speechError = MutableStateFlow<SpeechUnavailable?>(null)
  private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected)
  private val _usingOffline = MutableStateFlow(false)
  private val _capReached = MutableStateFlow(false)
  private val _lastFallbackOffline = MutableStateFlow(false)
  private val _lastOfflineReason = MutableStateFlow<LiveWarning?>(null)
  private val _offlineReason = MutableStateFlow<LiveWarning?>(null)

  /** Last session failure (null when none); cleared on the next [start]. */
  val failure: StateFlow<Throwable?> = _failure

  override val state: StateFlow<ListenState> = _state
  override val elapsedSeconds: StateFlow<Int> = _elapsed
  override val audioLevel: StateFlow<Float> = _level
  override val captions: StateFlow<List<Caption>> = _captions
  override val allCaptions: StateFlow<List<Caption>> = _allCaptions
  override val captionItems: StateFlow<List<LiveCaptionItem>> = _items

  override fun showHidden(connection: Int, speakerIndex: Int) {
    // Connection numbers are unique across runs, so only the run that owns the mark reacts.
    // LiveSession is not thread-safe: the call is posted to the session's single-thread scope.
    val targets = runs.toList()
    scope.launch { targets.forEach { it.showHidden(connection, speakerIndex) } }
  }

  override val sessionNumber: StateFlow<Int> = _sessionNumber

  override fun sessionCaptions(number: Int): Flow<List<Caption>> {
    val feed = feeds[number] ?: return emptyFlow()
    return combine(feed.captions, feed.done) { list, done -> list to done }
      .transformWhile {
        emit(it.first)
        !it.second
      }
  }

  override val continuedSessionId: StateFlow<Long?> = _continuedSessionId

  override val connection: StateFlow<ConnectionState> = _connection

  /** Offline-only setting, daily cap reached, or the newest translated caption came offline. */
  override val usingOffline: StateFlow<Boolean> = _usingOffline

  /** The setting or the cap first; otherwise the reason of the newest translated caption. */
  override val offlineReason: StateFlow<LiveWarning?> = _offlineReason

  override val activeEngine: StateFlow<ActiveSpeechEngine> = _activeEngine
  override val speechError: StateFlow<SpeechUnavailable?> = _speechError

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
            current?.keepAlive()
          }
        }
    }
  }

  private fun clearSelfSpeaking() {
    _selfSpeaking.value = false
    keepAliveJob?.cancel()
    keepAliveJob = null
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
    beginSession(null)
    begin()
  }

  override fun continueSession(sessionId: Long) {
    if (_state.value != ListenState.Idle) return
    beginSession(sessionId)
    begin()
    val repo = sessions ?: return
    scope.launch {
      try {
        val stored = repo.session(sessionId).first()?.summary?.durationSec ?: 0
        // Seconds counted while loading are kept.
        _elapsed.value += stored
        repo.speakers(sessionId).first().forEach { (index, info) ->
          // The "Đây là tôi" mark is not restored: speaker numbers belong to one connection, so
          // nobody is hidden until the user marks a voice again.
          info.name?.let { speakers.rename(index, it) }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        // The timer and names are a convenience; the run goes on without them.
      }
    }
  }

  /** Clears the previous session's state and counts a new one. */
  private fun beginSession(continued: Long?) {
    // Replies still on their way belong to the old session; drop them.
    live = null
    captionsJob?.cancel()
    captionsJob = null
    runs.clear()
    _elapsed.value = 0
    speakers.reset()
    _captions.value = emptyList()
    _allCaptions.value = emptyList()
    _items.value = emptyList()
    _continuedSessionId.value = continued
    _sessionNumber.value += 1
    feeds[_sessionNumber.value] = Feed()
    feeds.keys.removeAll { it < _sessionNumber.value - KEPT_FEEDS }
  }

  private fun begin() {
    _state.value = ListenState.Listening
    _failure.value = null
    live = null
    captionsJob?.cancel()
    val earlier = runs.toList()
    val feed = feeds[_sessionNumber.value]
    // Ids go on from the earlier runs, so the recorder never mixes up two captions.
    val firstId = (earlier.flatMap { it.allCaptions.value }.maxOfOrNull { it.id } ?: 0) + 1
    _connection.value = ConnectionState.Connected
    _usingOffline.value = false
    _lastFallbackOffline.value = false
    _lastOfflineReason.value = null
    _offlineReason.value = null
    _capReached.value = false
    _speechError.value = null
    _activeEngine.value = ActiveSpeechEngine.DEEPGRAM
    launcher.startService()
    launchTimer()
    session =
      scope.launch {
        try {
          val source = settings.settings.first().speechSource
          // A fresh engine per session: it starts on Deepgram again and never switches back.
          val speech = FailoverSpeechEngine(source, speechFactory, sonioxFactory, hasKey, backoffMs)
          current = speech
          _activeEngine.value = speech.activeEngine.value
          launch { speech.connection.collect { _connection.value = it } }
          launch { speech.activeEngine.collect { _activeEngine.value = it } }
          launch {
            speech.speechError.collect {
              _speechError.value = it
              // Listening ends; stop() runs on the outer scope so this job can cancel safely.
              if (it != null) scope.launch { stop() }
            }
          }
          launch {
            combine(settings.settings.map { it.offlineOnly }, _capReached, _lastFallbackOffline) {
                a,
                b,
                c ->
                a || b || c
              }
              .collect { _usingOffline.value = it }
          }
          launch {
            combine(
                settings.settings.map { it.offlineOnly },
                _capReached,
                _lastFallbackOffline,
                _lastOfflineReason,
              ) { only, cap, last, reason ->
                when {
                  only -> LiveWarning.OfflineOnly
                  cap -> LiveWarning.DailyCap
                  last -> reason
                  else -> null
                }
              }
              .collect { _offlineReason.value = it }
          }
          refreshCap()
          val events =
            speech.events(
              audio
                .frames()
                .onEach { _level.value = if (isOpen()) rms(it) else 0f }
                .filter { isOpen() }
            )
          // The limiter is shared with text translation, which uses wall-clock instants: map the
          // queue's monotonic time onto the wall clock so both agree on when slots free up.
          val wallStartMs = clock.instant().toEpochMilli()
          val monoStartMs = nowMs()
          // Limit off and a paid first model: no slot, every final goes out at once. Read per
          // caption, so a change in Cài đặt applies from the next one.
          val latest = java.util.concurrent.atomic.AtomicReference(settings.settings.first())
          val gone = java.util.concurrent.atomic.AtomicReference<Set<String>>(emptySet())
          val settingsJob = scope.launch { settings.settings.collect { latest.set(it) } }
          val goneJob = scope.launch { unavailable.collect { gone.set(it) } }
          val live =
            LiveSession(
              events,
              liveTranslator,
              // One request per card while slots are plentiful; below the reserve cards group.
              CaptionQueue(
                rateLimiter,
                maxSentences = 3,
                instantWhileAbove = LIVE_SLOT_RESERVE,
                instantOf = wallClockOf(wallStartMs, monoStartMs),
                skipSlot = {
                  val s = latest.get()
                  // Same pick as the translator, minus its thinking-model reorder: a model that
                  // is only reordered still takes its own slot in the translator (within 18/min).
                  s.models
                    .firstOrNull { it !in gone.get() }
                    ?.let { !takesSlot(it, s.perMinuteLimit) } == true
                },
              ),
              scope,
              speakers,
              firstId = firstId,
              latencyLog = latencyLog,
              drafts = drafts,
              nowMs = nowMs,
              firstConnection = earlier.maxOfOrNull { it.nextConnection } ?: 0,
            )
          this@RealLiveSessionController.live = live
          runs += live
          val all = earlier + live
          captionsJob =
            scope.launch {
              launch {
                joined(all.map { it.allCaptions }).collect {
                  // The recorder's feed goes on after a new session began; the screen's does not.
                  feed?.captions?.value = it
                  if (this@RealLiveSessionController.live === live) _allCaptions.value = it
                }
              }
              launch {
                combine(all.map { it.items }) { it.toList().flatten() }
                  .collect { if (this@RealLiveSessionController.live === live) _items.value = it }
              }
              joined(all.map { it.captions }).collect { publish(live, it) }
            }
          try {
            live.join()
          } finally {
            settingsJob.cancel()
            goneJob.cancel()
          }
          live.failure?.let { throw it }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          // Mic init/read failure or RECORD_AUDIO denied: reset instead of crashing the app.
          _failure.value = e
          stop()
        }
      }
  }

  /** Late replies of an earlier run still fill in its captions. */
  private fun joined(lists: List<StateFlow<List<Caption>>>): Flow<List<Caption>> =
    combine(lists) { it.toList().flatten() }

  private fun publish(from: LiveSession, list: List<Caption>) {
    if (live !== from) return
    _captions.value = list
    val last = list.lastOrNull { !it.isInterim && it.source != null }
    if (last != null) {
      _lastFallbackOffline.value = last.source == CaptionSource.Offline
      _lastOfflineReason.value = last.offlineReason
      scope.launch { refreshCap() }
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
    val finishing = live
    // The last batch still gets translated; the collector ends when it is done.
    val collector = captionsJob
    val feed = feeds[_sessionNumber.value]
    if (finishing != null && collector != null) {
      val finished = runs.toList()
      feed?.closing = true
      scope.launch {
        // Stopped on the scope thread, where every other call into LiveSession runs.
        finishing.stop()
        finishing.join()
        // Written explicitly, so the last reply is never lost to conflation.
        feed?.captions?.value = finished.flatMap { it.allCaptions.value }
        feed?.done?.value = true
        collector.cancel()
      }
    } else {
      if (finishing != null) scope.launch { finishing.stop() }
      if (feed != null && !feed.closing) feed.done.value = true
    }
    captionsJob = null
    session?.cancel()
    timer = null
    session = null
    current?.close()
    current = null
    _connection.value = ConnectionState.Connected
    _usingOffline.value = false
    _offlineReason.value = null
    _state.value = ListenState.Idle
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
          if (_elapsed.value % CAP_POLL_SECONDS == 0) refreshCap()
        }
      }
  }

  private suspend fun refreshCap() {
    try {
      _capReached.value = usage.usage(clock.instant()).remaining <= 0
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      // The cap flag is advisory; keep the last value.
    }
  }

  private suspend fun countSecond() {
    val now = clock.instant()
    val engine = _activeEngine.value
    val last = pendingAt
    val otherEngine = pendingEngine != null && pendingEngine != engine
    if (last != null && (utcDate(last) != utcDate(now) || otherEngine)) flush()
    pendingSeconds++
    pendingAt = now
    pendingEngine = engine
    if (pendingSeconds >= FLUSH_SECONDS) flush()
  }

  private fun flushAsync() {
    if (pendingSeconds > 0) scope.launch { flush() }
  }

  private suspend fun flush() {
    val seconds = pendingSeconds
    val at = pendingAt
    val engine = pendingEngine ?: ActiveSpeechEngine.DEEPGRAM
    if (seconds <= 0 || at == null) return
    // Reset before the suspend call so a second is never recorded twice.
    pendingSeconds = 0
    pendingAt = null
    pendingEngine = null
    try {
      flushMutex.withLock {
        when (engine) {
          ActiveSpeechEngine.DEEPGRAM -> usage.recordDeepgramSeconds(at, seconds)
          ActiveSpeechEngine.SONIOX -> usage.recordSonioxSeconds(at, seconds)
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      // Usage is an estimate; a storage failure must not end the session.
    }
  }

  private object UnavailableSpeechEngine : SpeechEngine {
    override fun events(audio: kotlinx.coroutines.flow.Flow<ByteArray>) =
      kotlinx.coroutines.flow.flowOf<SpeechEvent>(
        SpeechEvent.Failed("Soniox is not configured", SpeechFailureKind.AuthRejected)
      )

    override fun close() {}
  }

  private companion object {
    const val KEEP_ALIVE_INTERVAL_MS = 5_000L
    const val FLUSH_SECONDS = 60
    const val CAP_POLL_SECONDS = 5

    /** Older sessions whose feed is kept for a recorder that is slow to start. */
    const val KEPT_FEEDS = 8

    /** Slots of the minute kept for new cards; below it cards group and retries wait. */
    const val LIVE_SLOT_RESERVE = 4
  }
}
