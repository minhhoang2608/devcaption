package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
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

  @Test
  fun rows_haveDesignInsetAnd1dpRowDivider() {
    val rows = (0 until 2).map { UsageDayRow("2025-03-0${7 - it}", 0, 0, "0.0") }
    rule.setContent { DevCaptionTheme { UsageStatsScreen(UsageStatsUiState(rows, false)) } }
    val screen = rule.onNodeWithTag("screen_usage_stats").getUnclippedBoundsInRoot()
    val day = rule.onNodeWithTag("usage_llm_0").getUnclippedBoundsInRoot()
    assertEquals(14.dp, day.left - screen.left)
    for (i in 0 until 2) {
      val divider = rule.onNodeWithTag("usage_divider_$i", useUnmergedTree = true)
      divider.assertHeightIsEqualTo(1.dp)
      val b = divider.getUnclippedBoundsInRoot()
      assertEquals(14.dp, b.left - screen.left)
      assertEquals(14.dp, screen.right - b.right)
    }
  }
}
