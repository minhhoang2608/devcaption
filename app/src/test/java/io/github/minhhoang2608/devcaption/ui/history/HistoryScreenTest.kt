package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HistoryScreenTest {
  @get:Rule val rule = createComposeRule()

  private val items =
    listOf(
      HistoryItem(2, "src two", "kết quả hai", Direction.EN_VI, "OpenRouter", createdAt = 2),
      HistoryItem(1, "src one", "kết quả một", Direction.VI_EN, "ML Kit", true, createdAt = 1),
    )
  private val calls = mutableListOf<String>()

  private fun show() =
    rule.setContent {
      DevCaptionTheme {
        HistoryScreen(
          state = HistoryUiState(items = items),
          onQueryChange = { calls += "q:$it" },
          onToggleFavoritesOnly = { calls += "fav" },
          onToggleFavorite = { id, f -> calls += "star:$id:$f" },
          onDelete = { calls += "del:$it" },
          onBack = { calls += "back" },
        )
      }
    }

  @Test
  fun rendersItemsAndLabels() {
    show()
    rule.onNodeWithTag("history_item_2").assertIsDisplayed()
    rule.onNodeWithTag("history_item_1").assertIsDisplayed()
    rule.onNodeWithText("Tìm kiếm").assertIsDisplayed()
    rule.onNodeWithText("Chỉ yêu thích").assertIsDisplayed()
    rule.onNodeWithText("kết quả hai").assertIsDisplayed()
  }

  @Test
  fun switchingTabsKeepsTranslations() {
    var tab by mutableStateOf(HistoryTab.Translations)
    rule.setContent {
      DevCaptionTheme {
        HistoryScreen(
          state = HistoryUiState(items = items),
          onQueryChange = {},
          onToggleFavoritesOnly = {},
          onToggleFavorite = { id, f -> calls += "star:$id:$f" },
          onDelete = {},
          onBack = {},
          selectedTab = tab,
          onTabChange = { tab = it },
          sessionsContent = { Text("sessions-here") },
        )
      }
    }
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.onNodeWithText("sessions-here").assertIsDisplayed()
    rule.onNodeWithTag("history_item_2").assertDoesNotExist()
    rule.onNodeWithTag("history_tab_translations").performClick()
    rule.onNodeWithTag("history_item_2").assertIsDisplayed()
    rule.onNodeWithTag("history_star_2").performClick()
    assertEquals(listOf("star:2:true"), calls)
  }

  @Test
  fun interactionsCallBack() {
    show()
    rule.onNodeWithTag("history_search").performTextInput("x")
    rule.onNodeWithTag("history_filter_favorites").performClick()
    rule.onNodeWithTag("history_star_2").performClick()
    rule.onNodeWithTag("history_star_1").performClick()
    rule.onNodeWithTag("history_delete_2").performClick()
    rule.onNodeWithTag("history_back").performClick()
    assertEquals(listOf("q:x", "fav", "star:2:true", "star:1:false", "del:2", "back"), calls)
  }

  @Test
  fun translationRows_flatWithOneDpDividerInside14dpInset() {
    show()
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    val search = rule.onNodeWithTag("history_search").getUnclippedBoundsInRoot()
    assertEquals(14.dp, search.left - root.left)
    assertEquals(14.dp, root.right - search.right)
    for (id in listOf(1, 2)) {
      val divider = rule.onNodeWithTag("history_divider_$id", useUnmergedTree = true)
      divider.assertHeightIsEqualTo(1.dp)
      val b = divider.getUnclippedBoundsInRoot()
      assertEquals(14.dp, b.left - root.left)
      assertEquals(14.dp, root.right - b.right)
    }
  }
}
