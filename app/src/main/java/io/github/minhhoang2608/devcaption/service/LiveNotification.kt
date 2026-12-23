package io.github.minhhoang2608.devcaption.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.ui.live.formatElapsed

const val CHANNEL_ID = "live_caption"
const val PENDING_INTENT_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

data class NotificationActionSpec(
  val title: String,
  val intentAction: String,
  val requestCode: Int,
)

data class LiveNotificationLabels(val stop: String, val pause: String, val resume: String)

fun liveNotificationActions(
  state: ListenState,
  labels: LiveNotificationLabels,
): List<NotificationActionSpec> =
  listOf(
    NotificationActionSpec(
      if (state == ListenState.Paused) labels.resume else labels.pause,
      LiveCaptionService.ACTION_TOGGLE_PAUSE,
      2,
    ),
    NotificationActionSpec(labels.stop, LiveCaptionService.ACTION_STOP, 1),
  )

/** Runs a notification action on [controller]; any other intent action does nothing. */
fun handleLiveAction(action: String?, controller: LiveSessionController) {
  when (action) {
    LiveCaptionService.ACTION_STOP -> controller.stop()
    LiveCaptionService.ACTION_TOGGLE_PAUSE ->
      if (controller.state.value == ListenState.Paused) controller.resume() else controller.pause()
  }
}

/**
 * The listening notification: timer, newest caption, pause and stop. A phone that hides sensitive
 * content on the lock screen shows the public version, which has everything but the caption.
 */
fun buildLiveNotification(context: Context, content: LiveNotificationContent): Notification {
  val public = baseNotification(context, content).build()
  return baseNotification(context, content)
    .setContentText(content.caption)
    .setStyle(content.caption?.let { NotificationCompat.BigTextStyle().bigText(it) })
    .setPublicVersion(public)
    .build()
}

/** Everything except the caption. */
private fun baseNotification(
  context: Context,
  content: LiveNotificationContent,
): NotificationCompat.Builder {
  val labels =
    LiveNotificationLabels(
      context.getString(R.string.live_notif_stop),
      context.getString(R.string.live_notif_pause),
      context.getString(R.string.live_notif_resume),
    )
  val builder =
    NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
  if (content.state == ListenState.Paused) {
    // The system timer cannot stand still, so a paused session shows its time as text.
    builder
      .setContentTitle(context.getString(R.string.live_notif_channel))
      .setSubText(formatElapsed(content.elapsedSeconds))
      .setShowWhen(false)
  } else {
    builder
      .setContentTitle(context.getString(R.string.live_notif_title))
      .setWhen(content.timerBaseMs)
      .setShowWhen(true)
      .setUsesChronometer(true)
  }
  for (spec in liveNotificationActions(content.state, labels)) {
    val intent = Intent(context, LiveCaptionService::class.java).setAction(spec.intentAction)
    val pi = PendingIntent.getService(context, spec.requestCode, intent, PENDING_INTENT_FLAGS)
    builder.addAction(0, spec.title, pi)
  }
  return builder
}
