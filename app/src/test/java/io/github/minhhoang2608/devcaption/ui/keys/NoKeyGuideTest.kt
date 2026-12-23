package io.github.minhhoang2608.devcaption.ui.keys

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoKeyGuideTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun deepgramOnly_namesDeepgram_andButtonCallsBack() {
    var opened = 0
    rule.setContent {
      DevCaptionTheme { NoKeyGuide(setOf(KeyService.DEEPGRAM), onOpenSettings = { opened++ }) }
    }
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule.onNodeWithText("Cần API key Deepgram").assertIsDisplayed()
    rule.onNodeWithTag("no_key_open_settings").performClick()
    assertEquals(1, opened)
  }

  @Test
  fun both_namesBothServices() {
    rule.setContent {
      DevCaptionTheme {
        NoKeyGuide(setOf(KeyService.OPENROUTER, KeyService.DEEPGRAM), onOpenSettings = {})
      }
    }
    rule.onNodeWithText("Cần API key OpenRouter + Deepgram").assertIsDisplayed()
  }
}
