package io.github.minhhoang2608.devcaption.service

import android.app.Application
import android.app.Notification
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.domain.ListenState
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The notification as the system gets it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveNotificationContentTest {
  private val app: Application = ApplicationProvider.getApplicationContext()
  private val caption = "Vậy ai sẽ lo phần hotfix cho API gateway?"
  private val startedAt = 1_798_000_000_000

  private fun content(state: ListenState = ListenState.Listening, caption: String? = this.caption) =
    LiveNotificationContent(state, 42 * 60 + 10, startedAt, caption)

  private fun Notification.text(key: String) = extras.getCharSequence(key)?.toString()

  /** Everything readable in the notification. */
  private fun Notification.allText(): String =
    extras.keySet().joinToString("\n") { @Suppress("DEPRECATION") extras.get(it).toString() } +
      "\n" +
      tickerText

  @Test
  fun listeningShowsTimerNewestCaptionAndBothActions() {
    val n = buildLiveNotification(app, content())
    assertEquals("Đang nghe và dịch", n.text(Notification.EXTRA_TITLE))
    assertEquals(caption, n.text(Notification.EXTRA_TEXT))
    assertEquals(caption, n.text(Notification.EXTRA_BIG_TEXT))
    assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
    assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_WHEN))
    assertEquals(startedAt, n.`when`)
    assertEquals(listOf("Tạm dừng", "Dừng"), n.actions.map { it.title.toString() })
  }

  @Test
  fun pausedShowsTheFrozenTimeAndResume() {
    val n = buildLiveNotification(app, content(ListenState.Paused))
    assertEquals("42:10", n.text(Notification.EXTRA_SUB_TEXT))
    assertFalse(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
    assertEquals(caption, n.text(Notification.EXTRA_TEXT))
    assertEquals(listOf("Tiếp tục", "Dừng"), n.actions.map { it.title.toString() })
  }

  @Test
  fun publicVersionHasTimerAndActionsButNoCaption() {
    for (state in listOf(ListenState.Listening, ListenState.Paused)) {
      val n = buildLiveNotification(app, content(state))
      assertEquals(Notification.VISIBILITY_PRIVATE, n.visibility)
      assertTrue(n.allText().contains(caption))
      val public = n.publicVersion
      assertFalse(public.allText().contains(caption))
      assertNull(public.text(Notification.EXTRA_TEXT))
      assertEquals(n.text(Notification.EXTRA_TITLE), public.text(Notification.EXTRA_TITLE))
      assertEquals(n.text(Notification.EXTRA_SUB_TEXT), public.text(Notification.EXTRA_SUB_TEXT))
      if (state == ListenState.Listening) assertEquals(startedAt, public.`when`)
      assertEquals(2, public.actions.size)
    }
  }

  @Test
  fun beforeTheFirstCaptionThereIsNoText() {
    val n = buildLiveNotification(app, content(caption = null))
    assertNull(n.text(Notification.EXTRA_TEXT))
    assertEquals("Đang nghe và dịch", n.text(Notification.EXTRA_TITLE))
  }

  @Test
  fun buttonsReachTheController() {
    val controller = FakeLiveSessionController(TestScope())
    controller.start()
    fun press(label: String) {
      val n = buildLiveNotification(app, content(controller.state.value))
      val intent = shadowOf(n.actions.single { it.title == label }.actionIntent).savedIntent
      assertEquals(LiveCaptionService::class.java.name, intent.component?.className)
      handleLiveAction(intent.action, controller)
    }
    press("Tạm dừng")
    assertEquals(ListenState.Paused, controller.state.value)
    press("Tiếp tục")
    assertEquals(ListenState.Listening, controller.state.value)
    handleLiveAction(null, controller)
    assertEquals(ListenState.Listening, controller.state.value)
    handleLiveAction(LiveCaptionService.ACTION_REPOST_NOTIFICATION, controller)
    assertEquals(ListenState.Listening, controller.state.value)
    press("Dừng")
    assertEquals(ListenState.Idle, controller.state.value)
  }
}
