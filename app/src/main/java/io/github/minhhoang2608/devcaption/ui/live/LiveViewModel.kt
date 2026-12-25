package io.github.minhhoang2608.devcaption.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.data.fake.FakeNotificationPermission
import io.github.minhhoang2608.devcaption.data.fake.FakeNotificationPromptStore
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.ConnectionState
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.MicPermission
import io.github.minhhoang2608.devcaption.domain.NoSpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.NoopLiveServiceLauncher
import io.github.minhhoang2608.devcaption.domain.NotificationPermission
import io.github.minhhoang2608.devcaption.domain.NotificationPromptStore
import io.github.minhhoang2608.devcaption.domain.RateLimiter
import io.github.minhhoang2608.devcaption.domain.ReadinessChecker
import io.github.minhhoang2608.devcaption.domain.ReadinessRow
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.SpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.llmCallsLeft
import io.github.minhhoang2608.devcaption.domain.withSpeechError
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LiveEvent {
  data object RequestMicPermission : LiveEvent

  data object RequestNotificationPermission : LiveEvent
}

private data class NetworkState(
  val reconnecting: Boolean,
  val offline: Boolean,
  val engine: ActiveSpeechEngine,
  val error: SpeechUnavailable?,
  val offlineReason: LiveWarning?,
)

/** What only the screen before listening shows. */
private data class IdleInfo(
  val readiness: List<ReadinessRow> = emptyList(),
  val latestSession: SessionSummary? = null,
  val savedSession: SessionSummary? = null,
  val savedSummary: SessionSummaryState? = null,
  val nowMillis: Long = 0,
)

class LiveViewModel(
  private val controller: LiveSessionController,
  settings: SettingsRepository,
  private val speakerDirectory: SpeakerDirectory = NoSpeakerDirectory,
  usageCounter: UsageCounter? = null,
  clock: Clock = Clock.systemUTC(),
  rateLimiter: RateLimiter? = null,
  private val readiness: ReadinessChecker? = null,
  private val sessions: SessionRepository? = null,
  /** Ids of sessions that were stopped and stored with at least one caption. */
  savedSessions: Flow<Long> = emptyFlow(),
  private val micPermission: MicPermission = MicPermission { true },
  /** The service of every key saved; a new key clears that service's speech error. */
  keySaves: Flow<KeyService> = emptyFlow(),
  private val notificationPermission: NotificationPermission = FakeNotificationPermission(false),
  private val notificationPrompts: NotificationPromptStore = FakeNotificationPromptStore(),
  private val launcher: LiveServiceLauncher = NoopLiveServiceLauncher,
) : ViewModel() {
  private val settingsRepository = settings

  /** Read again on every resume; the answer to the last question is in the settings. */
  private val micGranted = MutableStateFlow(micPermission.isGranted())
  private val tabVisible = MutableStateFlow(true)

  /** The number of the session whose NoCredit screen the user has left. */
  private val noCreditSeenIn = MutableStateFlow<Int?>(null)
  private val idleRefreshes = MutableStateFlow(0)

  /** The notification banner is armed for this session and not closed yet. */
  private val notificationBanner = MutableStateFlow(false)

  /** The session of the "Đã lưu phiên" sheet; null while the sheet is closed. */
  private val savedId = MutableStateFlow<Long?>(null)

  /** What a granted microphone permission starts. */
  private var onMicGranted: () -> Unit = { listen { controller.start() } }
  private val _events = Channel<LiveEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  /**
   * The microphone level, kept out of [state]: the recorder reports it every 100 ms, and only the
   * level ring reads it, so a new level does not rebuild the whole screen state.
   */
  val audioLevel: StateFlow<Float> = controller.audioLevel

  private val base =
    combine(
      controller.state,
      controller.elapsedSeconds,
      tabVisible,
      noCreditSeenIn,
      controller.sessionNumber,
    ) { listen, elapsed, visible, seenIn, session ->
      LiveUiState(listen, elapsed, tabVisible = visible, noCreditSeen = seenIn == session)
    }

  private val network =
    combine(
      controller.connection,
      controller.usingOffline,
      controller.activeEngine,
      controller.speechError,
      controller.offlineReason,
    ) { conn, offline, engine, error, reason ->
      NetworkState(conn is ConnectionState.Reconnecting, offline, engine, error, reason)
    }

  private val withSettings =
    combine(
      base,
      controller.captions,
      controller.captionItems,
      settings.settings.onStart { emit(AppSettings()) },
      micGranted,
    ) { ui, captions, items, s, granted ->
      ui.copy(
        micDenied = s.micDenied && !granted,
        captions = captions,
        captionItems = items,
        captionSizeViSp = s.captionSizeViSp,
        captionSizeEnSp = s.captionSizeEnSp,
        showLatency = s.showLatency,
      )
    }

  /** Refreshed with the idle screen, after each caption batch and when the daily cap changes. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private val remaining: Flow<Int?> =
    if (usageCounter == null) {
      flowOf(null)
    } else {
      merge(
          flowOf(Unit),
          controller.captions.map {},
          settings.settings.map {},
          controller.state.map {},
          idleRefreshes.map {},
        )
        .mapLatest { usageCounter.usage(clock.instant()).remaining }
    }

  private val windowLeft: Flow<Int?> =
    if (rateLimiter == null) flowOf(null) else llmCallsLeft(rateLimiter, clock)

  private val meters =
    combine(remaining.onStart { emit(null) }, windowLeft.onStart { emit(null) }) { daily, window ->
      daily to window
    }

  @OptIn(ExperimentalCoroutinesApi::class)
  private val savedSession: Flow<SessionSummary?> =
    savedId.flatMapLatest { id ->
      if (id == null || sessions == null) flowOf(null) else sessions.session(id).map { it?.summary }
    }

  @OptIn(ExperimentalCoroutinesApi::class)
  private val savedSummary: Flow<SessionSummaryState?> =
    savedId.flatMapLatest { id ->
      if (id == null || sessions == null) flowOf(null) else sessions.observeSummary(id)
    }

  private val idle =
    combine(
        readiness?.rows ?: flowOf(emptyList<ReadinessRow>()),
        sessions?.latestSession ?: flowOf<SessionSummary?>(null),
        savedSession,
        savedSummary,
        idleRefreshes,
      ) { rows, latest, saved, summary, _ ->
        IdleInfo(rows, latest, saved, summary, clock.millis())
      }
      .onStart { emit(IdleInfo()) }

  val state: StateFlow<LiveUiState> =
    combine(withSettings, network, controller.selfSpeaking, speakerDirectory.speakers, meters) {
        ui,
        net,
        self,
        speakers,
        m ->
        ui.copy(
          remainingLlmCalls = m.first,
          llmCallsLeft = m.second,
          speakers = speakers,
          reconnecting = net.reconnecting,
          usingOffline = net.offline,
          offlineReason = net.offlineReason,
          activeEngine = net.engine,
          speechError = net.error,
          selfSpeaking = self,
        )
      }
      .combine(notificationBanner) { ui, banner -> ui.copy(showNotificationBanner = banner) }
      .combine(idle) { ui, info ->
        ui.copy(
          readiness = info.readiness.withSpeechError(ui.speechError),
          latestSession = info.latestSession,
          savedSession = info.savedSession,
          savedSummary = info.savedSummary,
          nowMillis = info.nowMillis,
        )
      }
      .stateIn(viewModelScope, SharingStarted.Eagerly, LiveUiState())

  init {
    viewModelScope.launch { keySaves.collect { controller.clearSpeechError(it) } }
    // A session that just ended used calls, so the rows are read again.
    viewModelScope.launch {
      controller.state.collect {
        if (it == ListenState.Idle) {
          notificationBanner.value = false
          refreshIdle()
        } else {
          savedId.value = null
        }
      }
    }
    viewModelScope.launch {
      savedSessions.collect {
        // Listening may already go on by the time the old session is stored.
        if (controller.state.value == ListenState.Idle) savedId.value = it
      }
    }
  }

  private fun refreshIdle() {
    readiness?.refresh()
    idleRefreshes.update { it + 1 }
  }

  fun onStartStop(hasPermission: Boolean) {
    when (controller.state.value) {
      ListenState.Listening,
      ListenState.Paused -> controller.stop()
      ListenState.Idle -> withMic(hasPermission) { listen { controller.start() } }
    }
  }

  /** "Nghe tiếp": goes on with the stored session [sessionId]. */
  fun onContinue(sessionId: Long, hasPermission: Boolean) {
    onSavedSessionClosed()
    withMic(hasPermission) { listen { controller.continueSession(sessionId) } }
  }

  /** "Tên phiên" in the "Đã lưu phiên" sheet; a blank name keeps the old one. */
  fun onRenameSession(sessionId: Long, title: String) {
    val trimmed = title.trim()
    if (sessions == null || trimmed.isEmpty()) return
    viewModelScope.launch { sessions.renameSession(sessionId, trimmed) }
  }

  fun onSavedSessionClosed() {
    savedId.value = null
  }

  /**
   * Every session start: listening begins whatever the notification answer is. Then the system
   * dialog is asked once; after a refusal the banner is armed instead.
   */
  private fun listen(start: () -> Unit) {
    start()
    notificationBanner.value = false
    if (!notificationPermission.needsRuntimeAsk() || notificationPermission.isGranted()) return
    viewModelScope.launch {
      if (!notificationPrompts.refused()) {
        _events.trySend(LiveEvent.RequestNotificationPermission)
      } else if (!notificationPrompts.neverRemind()) {
        notificationBanner.value = controller.state.value != ListenState.Idle
      }
    }
  }

  fun onNotificationPermissionResult(granted: Boolean) {
    if (granted) {
      launcher.repostNotification()
    } else {
      viewModelScope.launch { notificationPrompts.setRefused(true) }
    }
  }

  /** × on the banner: hidden until the next session start. */
  fun onNotificationBannerDismiss() {
    notificationBanner.value = false
  }

  /** "Không nhắc lại": hidden for good. */
  fun onNotificationNeverRemind() {
    notificationBanner.value = false
    viewModelScope.launch { notificationPrompts.setNeverRemind(true) }
  }

  /** The microphone row: only asks for the permission, listening does not start. */
  fun onFixMic() = requestMic {}

  private fun withMic(hasPermission: Boolean, listen: () -> Unit) {
    if (hasPermission) listen() else requestMic(listen)
  }

  private fun requestMic(granted: () -> Unit) {
    onMicGranted = granted
    _events.trySend(LiveEvent.RequestMicPermission)
  }

  fun onPermissionResult(granted: Boolean) {
    micGranted.value = granted
    viewModelScope.launch { settingsRepository.setMicDenied(!granted) }
    if (granted) onMicGranted()
    refreshIdle()
  }

  /**
   * A grant made in system settings opens the normal screen, but never starts listening. It also
   * clears the old answer: after an "Only this time" grant ends, the app asks again.
   */
  private fun refreshMic() {
    val granted = micPermission.isGranted()
    micGranted.value = granted
    if (!granted) return
    viewModelScope.launch {
      if (settingsRepository.settings.first().micDenied) settingsRepository.setMicDenied(false)
    }
  }

  /** Press-and-hold "Tôi đang nói": only meaningful while listening. */
  fun onSelfSpeaking(active: Boolean) {
    if (active && controller.state.value != ListenState.Listening) return
    controller.setSelfSpeaking(active)
  }

  /** "Tiếp tục" on the paused bar: the same call as the notification action. */
  fun onResume() {
    if (controller.state.value == ListenState.Paused) controller.resume()
  }

  /** Saves the speaker dialog: a blank [name] restores "Người N"; [isMe] hides their captions. */
  fun onSpeakerEdited(index: Int, name: String, isMe: Boolean) {
    speakerDirectory.rename(index, name)
    speakerDirectory.setMe(index, isMe)
  }

  /**
   * Saves the dialog of a "Câu của tôi đã ẩn" row. The name is always kept. Switching "Đây là tôi"
   * off shows the lines of that connection again and clears the current mark of the speaker too.
   */
  fun onHiddenEdited(index: Int, connection: Int, name: String, isMe: Boolean) {
    speakerDirectory.rename(index, name)
    if (isMe) return
    controller.showHidden(connection, index)
    if (speakerDirectory.isMe(index)) speakerDirectory.setMe(index, false)
  }

  /** Writes the shared caption size (Cài đặt reads the same value); clamped to 16–32. */
  fun onCaptionSize(sp: Int) {
    viewModelScope.launch {
      settingsRepository.setCaptionSizeViSp(sp.coerceIn(AppSettings.CAPTION_SIZE_RANGE))
    }
  }

  fun onVisibilityChanged(visible: Boolean) {
    tabVisible.value = visible
    if (visible) {
      refreshNotification()
      refreshMic()
      refreshIdle()
    }
  }

  /**
   * Allowed in the system settings while the session runs: the banner goes, the notification shows.
   */
  private fun refreshNotification() {
    if (!notificationBanner.value || !notificationPermission.isGranted()) return
    notificationBanner.value = false
    launcher.repostNotification()
  }

  /** The screen is no longer drawn: the app is in the background or another screen is open. */
  fun onScreenHidden() {
    if (state.value.showNoCredit) noCreditSeenIn.value = controller.sessionNumber.value
  }

  companion object {
    fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        LiveViewModel(
          container.liveSessionController,
          container.settingsRepository,
          container.speakerDirectory,
          container.usageCounter,
          container.clock,
          container.rateLimiter,
          container.readinessChecker,
          container.sessionRepository,
          container.sessionRecordingObserver.savedSessions,
          container.micPermission,
          container.keySaves,
          container.notificationPermission,
          container.notificationPromptStore,
          container.liveServiceLauncher,
        )
      }
    }
  }
}
