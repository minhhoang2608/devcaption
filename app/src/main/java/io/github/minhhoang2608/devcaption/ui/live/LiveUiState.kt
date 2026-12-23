package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.ReadinessRow
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable

data class LiveUiState(
  val listen: ListenState = ListenState.Idle,
  val elapsedSeconds: Int = 0,
  val micDenied: Boolean = false,
  val tabVisible: Boolean = true,
  val captions: List<Caption> = emptyList(),
  val captionSizeViSp: Int = 20,
  val captionSizeEnSp: Int = 14,
  /** "Hiện thời gian dịch": show each card's translation time. */
  val showLatency: Boolean = false,
  val reconnecting: Boolean = false,
  val usingOffline: Boolean = false,
  val offlineReason: LiveWarning? = null,
  val activeEngine: ActiveSpeechEngine = ActiveSpeechEngine.DEEPGRAM,
  val speechError: SpeechUnavailable? = null,
  val selfSpeaking: Boolean = false,
  val speakers: Map<Int, SpeakerInfo> = emptyMap(),
  val remainingLlmCalls: Int? = null,
  /** Calls left in the current 18/min window; null without a limiter. */
  val llmCallsLeft: Int? = null,
  val audioLevel: Float = 0f,
  /** The rows shown before listening; empty until they are read. */
  val readiness: List<ReadinessRow> = emptyList(),
  /** "Phiên gần nhất"; null when no session is saved. */
  val latestSession: SessionSummary? = null,
  /** The session that was just stopped, for the "Đã lưu phiên" sheet; null hides the sheet. */
  val savedSession: SessionSummary? = null,
  /** When the idle screen was last refreshed; decides what "Hôm nay" is. */
  val nowMillis: Long = 0,
) {
  /** The shared Vietnamese caption size (16–32 sp), the same value Cài đặt edits. */
  val captionTextSizeSp: Int
    get() = captionSizeViSp

  /** A speech error stays readable: the sheet never opens over it. */
  val showSavedSession: Boolean
    get() = savedSession != null && listen == ListenState.Idle && speechError == null

  /** Level for the ring: flat while the user is speaking. */
  val ringLevel: Float
    get() = if (selfSpeaking) 0f else audioLevel

  /** The custom name of speaker [index], or null (the UI shows "Người N"). */
  fun speakerName(index: Int): String? = speakers[index]?.name?.takeIf { it.isNotBlank() }

  fun isSelf(index: Int): Boolean = speakers[index]?.isMe == true

  val showSelfSpeakingButton: Boolean
    get() = listen == ListenState.Listening && !micDenied

  val showSelfSpeakingStatus: Boolean
    get() = selfSpeaking && showSelfSpeakingButton

  val showSpeechError: Boolean
    get() = speechError != null

  val showReconnectBar: Boolean
    get() = reconnecting && listen != ListenState.Idle && speechError == null

  val showSonioxLabel: Boolean
    get() =
      activeEngine == ActiveSpeechEngine.SONIOX && listen != ListenState.Idle && speechError == null

  val showStat: Boolean
    get() = listen != ListenState.Idle && speechError == null

  val showOfflineLabel: Boolean
    get() = usingOffline && listen != ListenState.Idle

  val showRemainingLlm: Boolean
    get() = !showOfflineLabel && remainingLlmCalls != null

  val keepScreenOn: Boolean
    get() = tabVisible && listen != ListenState.Idle

  val showLevel: Boolean
    get() = listen != ListenState.Idle

  val timerLabel: String
    get() = (if (listen != ListenState.Idle) "● " else "") + formatElapsed(elapsedSeconds)
}

/** Seconds with one decimal and a Vietnamese decimal comma: 1834 ms → "1,8". */
fun formatLatencySeconds(ms: Long): String {
  val tenths = (ms.coerceAtLeast(0) + 50) / 100
  return "${tenths / 10},${tenths % 10}"
}

/** "00:00", "59:59", then "1:02:05" from one hour on. */
fun formatElapsed(totalSeconds: Int): String {
  val s = totalSeconds.coerceAtLeast(0)
  val h = s / 3600
  val m = s % 3600 / 60
  val sec = s % 60
  return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}
