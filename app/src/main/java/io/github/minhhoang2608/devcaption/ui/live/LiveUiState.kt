package io.github.minhhoang2608.devcaption.ui.live

import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ListenState

data class LiveUiState(
  val listen: ListenState = ListenState.Idle,
  val elapsedSeconds: Int = 0,
  val audioLevel: Float = 0f,
  val micDenied: Boolean = false,
  val tabVisible: Boolean = true,
  val captions: List<Caption> = emptyList(),
  val captionSizeViSp: Int = 20,
  val captionSizeEnSp: Int = 14,
  val reconnecting: Boolean = false,
  val usingOffline: Boolean = false,
) {
  val showReconnectBar: Boolean
    get() = reconnecting && listen != ListenState.Idle

  val showOfflineLabel: Boolean
    get() = usingOffline && listen != ListenState.Idle

  val keepScreenOn: Boolean
    get() = tabVisible && listen != ListenState.Idle

  val showLevel: Boolean
    get() = listen != ListenState.Idle

  val timerLabel: String
    get() = (if (listen != ListenState.Idle) "● " else "") + formatElapsed(elapsedSeconds)
}

/** "00:00", "59:59", then "1:02:05" from one hour on. */
fun formatElapsed(totalSeconds: Int): String {
  val s = totalSeconds.coerceAtLeast(0)
  val h = s / 3600
  val m = s % 3600 / 60
  val sec = s % 60
  return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}
