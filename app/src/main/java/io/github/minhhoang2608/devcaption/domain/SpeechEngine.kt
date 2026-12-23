package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.Flow

/**
 * Speech-to-text engine (Deepgram, Soniox or a Fake).
 *
 * Audio format: PCM 16-bit little-endian, mono, 16 kHz, delivered in 100 ms frames (3200 bytes).
 */
interface SpeechEngine {
  /** Turns an audio stream into recognition events. Cold: collecting starts the session. */
  fun events(audio: Flow<ByteArray>): Flow<SpeechEvent>

  /**
   * Called about every 5 s while audio is withheld so a real engine can hold its connection.
   * Default: no-op.
   */
  fun keepAlive() {}

  /** Releases the connection. After this, [events] emits nothing. */
  fun close()
}

sealed interface SpeechEvent {
  /**
   * Partial text that may still change. [speakerIndex] is the diarized speaker when the engine
   * already knows it for this partial text, null otherwise.
   */
  data class Interim(val text: String, val speakerIndex: Int? = null) : SpeechEvent

  /** Finished utterance attributed to a speaker. */
  data class Final(val text: String, val speakerIndex: Int) : SpeechEvent

  /**
   * The speaker paused long enough for the engine to call the utterance over (Deepgram
   * `UtteranceEnd`). Not a failure: the pending sentence and batch can be translated at once.
   */
  data object UtteranceEnd : SpeechEvent

  /**
   * The engine now runs on a new connection (after a reconnect or a switch to another engine).
   * Speaker indexes of the earlier connection do not carry over: index 0 may be someone else.
   */
  data object NewConnection : SpeechEvent

  /** The engine failed; [reason] never contains keys. */
  data class Failed(val reason: String, val kind: SpeechFailureKind = SpeechFailureKind.Network) :
    SpeechEvent {
    /** Only network failures are worth a reconnect; auth and quota errors are not. */
    val retryable: Boolean
      get() = kind == SpeechFailureKind.Network
  }
}

/** Why a speech engine failed. */
enum class SpeechFailureKind {
  Network,
  AuthRejected,
  QuotaExhausted,
}
