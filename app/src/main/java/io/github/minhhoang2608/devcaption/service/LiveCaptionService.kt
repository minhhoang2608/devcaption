package io.github.minhhoang2608.devcaption.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/** Foreground service (type microphone) that keeps the live session alive in the background. */
class LiveCaptionService : Service() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val container
    get() = (application as DevCaptionApp).container

  private val controller: LiveSessionController
    get() = container.liveSessionController

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        getString(R.string.live_notif_channel),
        NotificationManager.IMPORTANCE_LOW,
      )
    getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    // Must call startForeground on every start to satisfy the foreground-service contract.
    try {
      ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        buildLiveNotification(this, controller.notificationContent(container.clock)),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
      )
    } catch (e: RuntimeException) {
      // SecurityException: RECORD_AUDIO not granted (Android 14+).
      // ForegroundServiceStartNotAllowedException (IllegalStateException, API 31+): started from
      // the background.
      controller.stop()
      stopSelf()
      return START_NOT_STICKY
    }
    handleLiveAction(intent?.action, controller)
    observeState()
    return START_NOT_STICKY
  }

  private var observing = false

  private fun observeState() {
    if (observing) return
    observing = true
    scope.launch {
      controller.state.collect { state ->
        if (state == ListenState.Idle) {
          ServiceCompat.stopForeground(
            this@LiveCaptionService,
            ServiceCompat.STOP_FOREGROUND_REMOVE,
          )
          stopSelf()
        }
      }
    }
    scope.launch {
      // Android drops notifications posted too often, so captions that arrive in between are
      // skipped and only the newest content is posted.
      controller.notificationUpdates(container.clock).conflate().collect { content ->
        post(content)
        delay(MIN_UPDATE_INTERVAL_MS)
      }
    }
  }

  private fun post(content: LiveNotificationContent) {
    // Never after the end: that would bring the removed notification back.
    if (content.state == ListenState.Idle || controller.state.value == ListenState.Idle) return
    // POST_NOTIFICATIONS denial is the expected failure here; the service keeps running.
    runCatching {
      @Suppress("MissingPermission")
      NotificationManagerCompat.from(this)
        .notify(NOTIFICATION_ID, buildLiveNotification(this, content))
    }
  }

  override fun onDestroy() {
    scope.cancel()
    controller.stop()
    super.onDestroy()
  }

  companion object {
    const val ACTION_STOP = "io.github.minhhoang2608.devcaption.action.STOP"
    const val ACTION_TOGGLE_PAUSE = "io.github.minhhoang2608.devcaption.action.TOGGLE_PAUSE"
    const val ACTION_REPOST_NOTIFICATION =
      "io.github.minhhoang2608.devcaption.action.REPOST_NOTIFICATION"
    const val NOTIFICATION_ID = 58
    private const val MIN_UPDATE_INTERVAL_MS = 500L
  }
}
