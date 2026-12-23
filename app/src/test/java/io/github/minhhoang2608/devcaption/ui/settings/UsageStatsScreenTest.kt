package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UsageStatsScreenTest {
  @get:Rule val rule = createComposeRule()

  /** The numbers of the mockup. */
  private val calls = listOf(210, 291, 18, 9, 98, 251, 39)
  private val state =
    UsageStatsUiState(
      bars = calls.mapIndexed { i, n -> UsageBar("${17 + i}/12", n, isToday = i == 6) },
      llmTotal = "916",
      offlineCalls = "57",
      deepgramMinutes = "168",
      sonioxMinutes = "0",
      remainingToday = "961",
      loading = false,
    )
  private val tiles = listOf("usage_offline", "usage_deepgram", "usage_soniox", "usage_remaining")

  private fun show(s: UsageStatsUiState = state, fontScale: Float = 1f, dark: Boolean = false) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          if (dark) assertEquals(darkDevCaptionColors(), LocalDevCaptionColors.current)
          Box(Modifier.size(300.dp, 460.dp)) { UsageStatsScreen(s) }
        }
      }
    }

  @Test
  fun totalAndTilesShowTheNumbers() {
    show()
    rule.onNodeWithTag("usage_total").assertTextEquals("916 lượt LLM")
    rule.onNodeWithText("7 ngày gần nhất, tính theo ngày UTC").assertExists()
    rule.onNodeWithTag("usage_offline").assertTextEquals("57", "Lượt offline")
    rule.onNodeWithTag("usage_deepgram").assertTextEquals("168", "Phút Deepgram")
    rule.onNodeWithTag("usage_soniox").assertTextEquals("0", "Phút Soniox")
    rule.onNodeWithTag("usage_remaining").assertTextEquals("961", "Còn lại hôm nay")
  }

  @Test
  fun chartHasASummaryAndEveryBarItsDayAndValue() {
    show()
    val days =
      listOf(
        "17/12: 210 lượt",
        "18/12: 291 lượt",
        "19/12: 18 lượt",
        "20/12: 9 lượt",
        "21/12: 98 lượt",
        "22/12: 251 lượt",
        "23/12: 39 lượt",
      )
    rule
      .onNodeWithTag("usage_chart")
      .assertContentDescriptionEquals("7 ngày gần nhất: ${days.joinToString(", ")}")
    days.forEachIndexed { i, text ->
      rule.onNodeWithTag("usage_day_$i").assertContentDescriptionEquals(text)
    }
  }

  @Test
  @Config(qualifiers = "w400dp-h800dp")
  fun sevenDaysFitWithoutScrollingAtTheNormalFontSize() = assertSevenDaysFit(Density(1f, 1f))

  @Test
  @Config(qualifiers = "w1000dp-h1300dp")
  fun sevenDaysFitAtADensityThatRoundsPixels() = assertSevenDaysFit(Density(2.625f, 1f))

  private fun assertSevenDaysFit(density: Density) {
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides density) {
        DevCaptionTheme { Box(Modifier.size(360.dp, 460.dp)) { UsageStatsScreen(state) } }
      }
    }
    val chart = rule.onNodeWithTag("usage_chart").getUnclippedBoundsInRoot()
    val first = rule.onNodeWithTag("usage_day_0").getUnclippedBoundsInRoot()
    val last = rule.onNodeWithTag("usage_day_6").getUnclippedBoundsInRoot()
    assertTrue("$first in $chart", first.left >= chart.left - 1.dp)
    assertTrue("$last in $chart", last.right <= chart.right + 1.dp)
  }

  @Test
  fun doubleFontSize_everythingIsReachable_andTilesStack() {
    show(fontScale = 2f, dark = true)
    rule.onNodeWithTag("usage_day_6").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("usage_day_0").performScrollTo().assertIsDisplayed()
    tiles.forEach { rule.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
    val bounds = tiles.map { rule.onNodeWithTag(it).getUnclippedBoundsInRoot() }
    assertEquals(1, bounds.map { it.left }.distinct().size)
    assertEquals(4, bounds.map { it.top }.distinct().size)
  }

  @Test
  fun unknownRemainingShowsADash() {
    show(state.copy(remainingToday = null))
    rule.onNodeWithTag("usage_remaining").assertTextEquals("–", "Còn lại hôm nay")
  }

  @Test
  fun loadingShowsNoNumbers() {
    show(UsageStatsUiState())
    rule.onNodeWithTag("screen_usage_stats").assertExists()
    rule.onNodeWithTag("usage_total").assertDoesNotExist()
  }
}
