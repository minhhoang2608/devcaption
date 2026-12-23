package io.github.minhhoang2608.devcaption.ui.keys

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyGateTest {
  @get:Rule val rule = createComposeRule()

  private val app: DevCaptionApp = ApplicationProvider.getApplicationContext()
  private val container = AppContainer(app, isE2E = true)

  private fun show(vararg required: KeyService) =
    rule.setContent {
      DevCaptionTheme {
        KeyGate(required.toSet(), InMemoryKeyStore(), onOpenSettings = {}, container) {
          Text("usable")
        }
      }
    }

  @Test
  fun noKey_showsTheGuide() {
    show(KeyService.OPENROUTER)
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule.onNodeWithText("usable").assertDoesNotExist()
  }

  @Test
  fun offlineOnly_opensTranslateWithoutAKey() {
    runBlocking { container.settingsRepository.setOfflineOnly(true) }
    show(KeyService.OPENROUTER)
    rule.onNodeWithText("usable").assertIsDisplayed()
    rule.onNodeWithTag("screen_no_key").assertDoesNotExist()
  }

  @Test
  fun offlineOnly_liveStillAsksForDeepgram() {
    runBlocking { container.settingsRepository.setOfflineOnly(true) }
    show(KeyService.OPENROUTER, KeyService.DEEPGRAM)
    rule.onNodeWithText("Cần API key Deepgram").assertIsDisplayed()
    rule.onNodeWithText("usable").assertDoesNotExist()
  }

  @Test
  fun errorSentencesAreVietnamese() {
    assertEquals("API key không hợp lệ", app.getString(R.string.key_invalid))
    assertEquals("Không có mạng", app.getString(R.string.key_no_network))
  }
}
