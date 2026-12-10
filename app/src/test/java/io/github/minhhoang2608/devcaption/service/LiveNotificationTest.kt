package io.github.minhhoang2608.devcaption.service

import android.app.PendingIntent
import io.github.minhhoang2608.devcaption.domain.ListenState
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveNotificationTest {
  private val labels = LiveNotificationLabels("Dừng", "Tạm dừng", "Tiếp tục")

  @Test
  fun listeningOffersStopAndPause() {
    val a = liveNotificationActions(ListenState.Listening, labels)
    assertEquals(listOf("Dừng", "Tạm dừng"), a.map { it.title })
    assertEquals(
      listOf(LiveCaptionService.ACTION_STOP, LiveCaptionService.ACTION_TOGGLE_PAUSE),
      a.map { it.intentAction },
    )
  }

  @Test
  fun pausedOffersResume() {
    val a = liveNotificationActions(ListenState.Paused, labels)
    assertEquals(listOf("Dừng", "Tiếp tục"), a.map { it.title })
  }

  @Test
  fun pendingIntentsAreImmutable() {
    assertTrue(PENDING_INTENT_FLAGS and PendingIntent.FLAG_IMMUTABLE != 0)
  }

  @Test
  fun manifestDeclaresMicrophoneService() {
    val m = File("src/main/AndroidManifest.xml").readText()
    assertTrue(".service.LiveCaptionService" in m)
    assertTrue("foregroundServiceType=\"microphone\"" in m)
    listOf(
        "RECORD_AUDIO",
        "FOREGROUND_SERVICE\"",
        "FOREGROUND_SERVICE_MICROPHONE",
        "POST_NOTIFICATIONS",
      )
      .forEach { assertTrue(it in m, it) }
  }
}
