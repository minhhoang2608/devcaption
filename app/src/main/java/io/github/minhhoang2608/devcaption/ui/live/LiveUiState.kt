package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem
import io.github.minhhoang2608.devcaption.domain.LiveWarning
import io.github.minhhoang2608.devcaption.domain.ReadinessRow
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause

data class LiveUiState(
  val listen: ListenState = ListenState.Idle,
  val elapsedSeconds: Int = 0,
  val micDenied: Boolean = false,
  val tabVisible: Boolean = true,
  val captions: List<Caption> = emptyList(),
  /** The caption list with placeholders for hidden "Đây là tôi" captions. */
  val captionItems: List<LiveCaptionItem> = captions.map { LiveCaptionItem.Card(it) },
  val captionSizeViSp: Int = 20,
  val captionSizeEnSp: Int = 14,
  /** "Hiện thời gian dịch": show each card's translation time. */
  val showLatency: Boolean = false,
  val reconnecting: Boolean = false,
  val usingOffline: Boolean = false,
  val offlineReason: LiveWarning? = null,
  val activeEngine: ActiveSpeechEngine = ActiveSpeechEngine.DEEPGRAM,
  val speechError: SpeechUnavailable? = null,
  /** The user has left the NoCredit screen of this session. */
  val noCreditSeen: Boolean = false,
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
  /** The AI summary of [savedSession]; the sheet never waits for it. */
  val savedSummary: SessionSummaryState? = null,
  /** The banner "Thông báo đang tắt" on the running screen. */
  val showNotificationBanner: Boolean = false,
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

  /** Listening is paused (from the notification); the session, timer and captions stay. */
  val paused: Boolean
    get() = listen == ListenState.Paused

  /** The button stays in place while paused, so the control bar does not move. */
  val showSelfSpeakingButton: Boolean
    get() = listen != ListenState.Idle && !micDenied

  val selfSpeakingEnabled: Boolean
    get() = listen == ListenState.Listening && !micDenied

  val showSelfSpeakingStatus: Boolean
    get() = selfSpeaking && showSelfSpeakingButton

  val showSpeechError: Boolean
    get() = speechError != null

  /**
   * Deepgram is out of credit and there is no Soniox key to go on with. Until the user leaves the
   * screen: it has no start button, and they may have added a key or credit when they come back.
   */
  val showNoCredit: Boolean
    get() =
      listen == ListenState.Idle &&
        !noCreditSeen &&
        speechError?.engine == ActiveSpeechEngine.DEEPGRAM &&
        speechError.cause == SpeechUnavailableCause.OutOfCredit &&
        speechError.sonioxKeyMissing

  val showReconnectBar: Boolean
    get() = reconnecting && listen != ListenState.Idle && !paused && speechError == null

  /** The offline reason bar and chip: not while paused, the paused bar wins. */
  val showOfflineReason: Boolean
    get() = offlineReason != null && !paused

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

  val timerLabel: String
    get() = formatElapsed(elapsedSeconds)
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
