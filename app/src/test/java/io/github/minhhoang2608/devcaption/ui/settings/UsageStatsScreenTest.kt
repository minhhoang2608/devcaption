package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UsageStatsScreenTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun rendersSevenRows() {
    val rows = (0 until 7).map { UsageDayRow("2025-03-0${7 - it}", 0, 0, "0.0") }
    rule.setContent { DevCaptionTheme { UsageStatsScreen(UsageStatsUiState(rows, false)) } }
    rule.onNodeWithTag("screen_usage_stats").assertIsDisplayed()
    (0 until 7).forEach { rule.onNodeWithTag("usage_day_$it").assertExists() }
    rule.onNodeWithTag("usage_llm_0").assertTextEquals("Lượt LLM: 0")
    rule.onNodeWithTag("usage_offline_0").assertTextEquals("Lượt offline: 0")
    rule.onNodeWithTag("usage_deepgram_0").assertTextEquals("Phút Deepgram: 0.0")
    rule.onNodeWithTag("usage_soniox_0").assertTextEquals("Phút Soniox: 0.0")
  }

  @Test
  fun rendersSonioxMinutes() {
    val rows = listOf(UsageDayRow("2025-03-07", 0, 0, "0.0", "1.5"))
    rule.setContent { DevCaptionTheme { UsageStatsScreen(UsageStatsUiState(rows, false)) } }
    rule.onNodeWithTag("usage_soniox_0").assertTextEquals("Phút Soniox: 1.5")
  }
}
