package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.takeWhile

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
data class SpeechUnavailable(
  val engine: ActiveSpeechEngine,
  val cause: SpeechUnavailableCause,
  /** Deepgram failed and no Soniox key is saved, so a Soniox key would help. */
  val sonioxKeyMissing: Boolean = false,
)

/** Drives a live-caption session. Functions are non-suspend so the UI can call them directly. */
interface LiveSessionController {
  val state: StateFlow<ListenState>
  val elapsedSeconds: StateFlow<Int>
  val audioLevel: StateFlow<Float>
  val captions: StateFlow<List<Caption>>

  /** Every caption including those of "Tôi" speakers; what the session recorder saves. */
  val allCaptions: StateFlow<List<Caption>>
    get() = captions

  /**
   * What the live screen lists: a card per visible caption and one placeholder per run of hidden
   * "Đây là tôi" captions.
   */
  val captionItems: StateFlow<List<LiveCaptionItem>>

  /**
   * Shows again the captions of [speakerIndex] on [connection] that a "Đây là tôi" mark hid, and
   * translates those that were never translated. Marks of the current connection can also be
   * removed through the speaker directory.
   */
  fun showHidden(connection: Int, speakerIndex: Int)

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

  /** Which session the captions belong to. It grows on every [start] and [continueSession]. */
  val sessionNumber: StateFlow<Int>

  /**
   * Every caption (including "Tôi") of session [number]. It completes once that session is stopped
   * and its last reply is in, so a reply that arrives after a new session began still reaches its
   * own session. The default stops as soon as another session begins.
   */
  fun sessionCaptions(number: Int): Flow<List<Caption>> =
    allCaptions.takeWhile { sessionNumber.value == number }

  /**
   * The stored session that the current run continues; null when the run began with [start]. The
   * recorder appends to that session instead of creating a new one.
   */
  val continuedSessionId: StateFlow<Long?>

  /**
   * Clears a speech error of [service] (a new key was saved for it). No-op unless idle or when the
   * error belongs to another engine.
   */
  fun clearSpeechError(service: KeyService)

  /** Starts listening in a new session: captions, speakers and the timer begin empty. */
  fun start()

  fun stop()

  /**
   * Starts listening and appends to the stored session [sessionId]: the timer goes on from its
   * saved duration and its speaker names come back. No-op unless idle.
   */
  fun continueSession(sessionId: Long)

  fun pause()

  fun resume()

  /**
   * Withholds ([active] = true) or resumes audio. No-op unless the state is
   * [ListenState.Listening].
   */
  fun setSelfSpeaking(active: Boolean)
}
