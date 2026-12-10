package io.github.minhhoang2608.devcaption.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ListenState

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
    NotificationActionSpec(labels.stop, LiveCaptionService.ACTION_STOP, 1),
    NotificationActionSpec(
      if (state == ListenState.Paused) labels.resume else labels.pause,
      LiveCaptionService.ACTION_TOGGLE_PAUSE,
      2,
    ),
  )

fun buildLiveNotification(context: Context, state: ListenState): Notification {
  val labels =
    LiveNotificationLabels(
      context.getString(R.string.live_notif_stop),
      context.getString(R.string.live_notif_pause),
      context.getString(R.string.live_notif_resume),
    )
  val builder =
    NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle(context.getString(R.string.app_name))
      .setContentText(context.getString(R.string.tab_live))
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
  for (spec in liveNotificationActions(state, labels)) {
    val intent = Intent(context, LiveCaptionService::class.java).setAction(spec.intentAction)
    val pi = PendingIntent.getService(context, spec.requestCode, intent, PENDING_INTENT_FLAGS)
    builder.addAction(0, spec.title, pi)
  }
  return builder.build()
}
