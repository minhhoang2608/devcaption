package io.github.minhhoang2608.devcaption.ui.live

import android.app.Application
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.service.AndroidLiveServiceLauncher
import io.github.minhhoang2608.devcaption.service.LiveCaptionService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveNotificationBannerTest {
  @get:Rule val rule = createComposeRule()

  private var enable = 0
  private var never = 0
  private var close = 0

  private fun show(state: LiveUiState) =
    rule.setContent {
      DevCaptionTheme {
        LiveScreen(
          state,
          onStartStop = {},
          onOpenSettings = {},
          onOpenSystemSettings = {},
          onNotificationEnable = { enable++ },
          onNotificationNeverRemind = { never++ },
          onNotificationClose = { close++ },
        )
      }
    }

  @Test
  fun banner_showsTextAndButtons_eachFiresItsCallback() {
    show(LiveUiState(listen = ListenState.Listening, showNotificationBanner = true))
    rule.onNodeWithTag("live_notif_banner").assertIsDisplayed()
    rule
      .onNodeWithText("Thông báo đang tắt, nên khi rời app bạn không tạm dừng hay dừng nghe được.")
      .assertIsDisplayed()
    rule.onNodeWithText("Bật thông báo").performClick()
    rule.onNodeWithText("Không nhắc lại").performClick()
    rule.onNodeWithContentDescription("Đóng").performClick()
    assertEquals(listOf(1, 1, 1), listOf(enable, never, close))
  }

  @Test
  fun banner_hiddenWhenNotSet() {
    show(LiveUiState(listen = ListenState.Listening, showNotificationBanner = false))
    rule.onNodeWithTag("live_notif_banner").assertDoesNotExist()
  }

  @Test
  fun notificationSettingsIntent_opensTheAppNotificationPage() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val intent = notificationSettingsIntent(app)
    assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
    assertEquals(app.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
  }

  @Test
  fun launcher_repostSendsTheRepostAction() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    AndroidLiveServiceLauncher(app).repostNotification()
    val started = shadowOf(app).nextStartedService
    assertEquals(LiveCaptionService.ACTION_REPOST_NOTIFICATION, started.action)
    assertEquals(LiveCaptionService::class.java.name, started.component?.className)
  }
}
