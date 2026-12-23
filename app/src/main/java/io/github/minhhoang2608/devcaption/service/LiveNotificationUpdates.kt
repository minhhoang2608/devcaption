package io.github.minhhoang2608.devcaption.service

import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import java.time.Clock
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the listening notification shows at one moment. */
data class LiveNotificationContent(
  val state: ListenState,
  val elapsedSeconds: Int,
  /** Epoch millis at which a timer that never paused would have started. */
  val timerBaseMs: Long,
  /** Newest final Vietnamese sentence; null before the first one. User content: never log it. */
  val caption: String?,
) {
  /** Never prints the caption. */
  override fun toString(): String =
    "LiveNotificationContent(state=$state, elapsedSeconds=$elapsedSeconds, " +
      "caption=<${caption?.length ?: 0} chars>)"
}

private fun contentOf(
  state: ListenState,
  elapsedSeconds: Int,
  captions: List<Caption>,
  clock: Clock,
) =
  LiveNotificationContent(
    state,
    elapsedSeconds,
    clock.millis() - elapsedSeconds * 1_000L,
    captions.lastOrNull { !it.isInterim && !it.vietnamese.isNullOrBlank() }?.vietnamese,
  )

/** The content right now. */
fun LiveSessionController.notificationContent(clock: Clock): LiveNotificationContent =
  contentOf(state.value, elapsedSeconds.value, captions.value, clock)

/**
 * The contents worth posting. The system draws the running timer by itself, so a passing second is
 * not one; a timer that jumped (a continued session) or drifted away is.
 */
fun LiveSessionController.notificationUpdates(clock: Clock): Flow<LiveNotificationContent> =
  combine(state, elapsedSeconds, captions) { s, elapsed, list ->
      contentOf(s, elapsed, list, clock)
    }
    .distinctUntilChanged { old, new -> old.looksLike(new) }

private fun LiveNotificationContent.looksLike(other: LiveNotificationContent): Boolean =
  state == other.state &&
    caption == other.caption &&
    if (state == ListenState.Paused) elapsedSeconds == other.elapsedSeconds
    else abs(timerBaseMs - other.timerBaseMs) < TIMER_TOLERANCE_MS

/** Above the up to one second that the whole-second timer is behind the clock. */
private const val TIMER_TOLERANCE_MS = 2_000L
