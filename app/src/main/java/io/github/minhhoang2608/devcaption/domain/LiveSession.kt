package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.StateFlow

enum class ListenState {
  Idle,
  Listening,
  Paused,
}

enum class CaptionSource {
  Online,
  Offline,
}

data class Caption(
  val id: Long,
  val speakerIndex: Int,
  val english: String,
  val vietnamese: String?,
  val source: CaptionSource?,
  val isInterim: Boolean,
  /** False for an interim line whose speaker the engine has not reported yet. */
  val speakerKnown: Boolean = !isInterim,
  /** Why the newest translation came offline; null while online or not translated yet. */
  val offlineReason: LiveWarning? = null,
  /** From the newest send of this card to the reply that filled its Vietnamese text. */
  val latencyMs: Long? = null,
  /** True while [vietnamese] is an instant on-device draft that a better translation replaces. */
  val draft: Boolean = false,
)

/** Link state of the online speech engine during a session. */
sealed interface ConnectionState {
  data object Connected : ConnectionState

  /** [attempt] starts at 1 for the first reconnect try. */
  data class Reconnecting(val attempt: Int) : ConnectionState
}

enum class ActiveSpeechEngine {
  DEEPGRAM,
  SONIOX,
}

enum class SpeechUnavailableCause {
  NoKey,
  Invalid,
  OutOfCredit,
}

/** The speech [engine] cannot be used because of [cause]. */
data class SpeechUnavailable(val engine: ActiveSpeechEngine, val cause: SpeechUnavailableCause)

/** Drives a live-caption session. Functions are non-suspend so the UI can call them directly. */
interface LiveSessionController {
  val state: StateFlow<ListenState>
  val elapsedSeconds: StateFlow<Int>
  val audioLevel: StateFlow<Float>
  val captions: StateFlow<List<Caption>>

  /** Every caption including those of "Tôi" speakers; what the session recorder saves. */
  val allCaptions: StateFlow<List<Caption>>
    get() = captions

  val connection: StateFlow<ConnectionState>

  /** True while captions come from the offline engine. */
  val usingOffline: StateFlow<Boolean>

  /** Why captions come from the offline engine; null while online or when the reason is unknown. */
  val offlineReason: StateFlow<LiveWarning?>
  val activeEngine: StateFlow<ActiveSpeechEngine>
  val speechError: StateFlow<SpeechUnavailable?>

  /**
   * True while the user is speaking and audio is withheld from the engine. Distinct from
   * [ListenState.Paused]: the session, timer and connection stay alive.
   */
  val selfSpeaking: StateFlow<Boolean>

  /**
   * Which session the captions belong to. It grows when a [start] begins a new session (the first
   * start, or the first one after [newSession]); a start after [stop] that continues the session
   * keeps it.
   */
  val sessionNumber: StateFlow<Int>

  /**
   * Starts listening. After [stop] it continues the same session: captions, speakers and the timer
   * are kept. Call [newSession] first to begin a new one.
   */
  fun start()

  fun stop()

  /** Clears the stopped session so the next [start] begins a new one. No-op unless idle. */
  fun newSession()

  fun pause()

  fun resume()

  /**
   * Withholds ([active] = true) or resumes audio. No-op unless the state is
   * [ListenState.Listening].
   */
  fun setSelfSpeaking(active: Boolean)
}
