package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.minhhoang2608.devcaption.ui.a11y.auditControls
import io.github.minhhoang2608.devcaption.ui.a11y.showAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The two parts of Lịch sử before anything is saved (mockups HistoryEmpty, SessionsEmpty). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HistoryEmptyTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()

  @Composable
  private fun History(
    tab: HistoryTab,
    translations: HistoryUiState = HistoryUiState(nothingSaved = true),
    sessions: SessionsUiState = SessionsUiState(nothingSaved = true),
  ) =
    HistoryScreen(
      state = translations,
      onQueryChange = {},
      onFavoritesOnlyChange = {},
      onToggleFavorite = { _, _ -> },
      onOpen = {},
      onDelete = {},
      onUndo = {},
      selectedTab = tab,
      onTryTranslate = { calls += "translate" },
      sessionsContent = {
        SessionList(
          sessions,
          onQueryChange = {},
          onOpen = {},
          onStartListening = { calls += "listen" },
        )
      },
    )

  private fun assertHeading(title: String) {
    rule
      .onNodeWithText(title)
      .performScrollTo()
      .assertIsDisplayed()
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
  }

  @Test
  fun translations_showTextAndButton_withoutSearchAndFilters() {
    rule.showAt(1f) { History(HistoryTab.Translations) }
    assertHeading("Chưa có bản dịch nào")
    rule.onNodeWithText("Mỗi lần dịch sẽ tự lưu ở đây để bạn tìm lại.").assertIsDisplayed()
    for (tag in listOf("history_search", "history_filter_all", "history_list")) {
      rule.onNodeWithTag(tag).assertDoesNotExist()
    }
    // The other part stays reachable.
    rule.onNodeWithTag("history_tab_sessions").assertIsDisplayed()
    rule.onNodeWithTag("history_empty_action").assertTextEquals("Dịch thử một câu").performClick()
    assertEquals(listOf("translate"), calls)
  }

  @Test
  fun sessions_showTextAndButton_withoutSearch() {
    rule.showAt(1f) { History(HistoryTab.Sessions) }
    assertHeading("Chưa có phiên nào")
    rule.onNodeWithText("Bật nghe trong cuộc họp tới, transcript sẽ nằm ở đây.").assertIsDisplayed()
    rule.onNodeWithTag("sessions_search").assertDoesNotExist()
    rule.onNodeWithTag("sessions_list").assertDoesNotExist()
    rule.onNodeWithTag("sessions_empty_action").assertTextEquals("Bắt đầu nghe").performClick()
    assertEquals(listOf("listen"), calls)
  }

  @Test
  fun searchWithoutResult_keepsTheField_andIsNotTheEmptyState() {
    rule.showAt(1f) { History(HistoryTab.Translations, HistoryUiState(query = "zzz")) }
    rule.onNodeWithTag("history_search").assertIsDisplayed()
    rule.onNodeWithTag("history_empty").assertDoesNotExist()
  }

  @Test
  fun sessionSearchWithoutResult_keepsTheField_andIsNotTheEmptyState() {
    rule.showAt(1f) { History(HistoryTab.Sessions, sessions = SessionsUiState(query = "zzz")) }
    rule.onNodeWithTag("sessions_search").assertIsDisplayed()
    rule.onNodeWithTag("sessions_empty").assertDoesNotExist()
  }

  @Test
  fun translations_at200Percent_buttonIsReachableAndWhole() {
    rule.showAt(2f) { History(HistoryTab.Translations) }
    assertTrue("history_empty_action" in rule.auditControls())
    assertHeading("Chưa có bản dịch nào")
  }

  @Test
  fun sessions_at200Percent_buttonIsReachableAndWhole() {
    rule.showAt(2f) { History(HistoryTab.Sessions) }
    assertTrue("sessions_empty_action" in rule.auditControls())
    assertHeading("Chưa có phiên nào")
  }

  @Test
  fun touchTargetsAndLabels_atNormalSize() {
    rule.showAt(1f) { History(HistoryTab.Sessions) }
    assertTrue("sessions_empty_action" in rule.auditControls())
  }
}
