package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionListTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()
  private val summary =
    SessionSummary(1, "Sprint planning", FakeSessionRepository.FIXTURE_START_MILLIS, 1500, 1, 1)

  private fun show() =
    rule.setContent {
      DevCaptionTheme {
        SessionList(
          state = SessionsUiState(sessions = listOf(summary)),
          onQueryChange = { calls += "q:$it" },
          onRename = { id, t -> calls += "rename:$id:$t" },
          onOpen = { calls += "open:$it" },
          zone = ZoneId.of("Asia/Ho_Chi_Minh"),
        )
      }
    }

  @Test
  fun rendersFixtureCard() {
    show()
    rule.onNodeWithText("Tìm, gõ không dấu cũng được").assertIsDisplayed()
    rule.onNodeWithText("Sprint planning").assertIsDisplayed()
    rule.onNodeWithText("09:00", substring = true).assertIsDisplayed()
    rule.onNodeWithText("25 phút", substring = true).assertIsDisplayed()
    rule.onNodeWithText("LLM 1 · offline 1").assertIsDisplayed()
  }

  @Test
  fun renameDialogCallsBack() {
    show()
    rule.onNodeWithTag("session_rename_1").performClick()
    rule.onNodeWithTag("session_rename_field").performTextClearance()
    rule.onNodeWithTag("session_rename_field").performTextInput("Retro")
    rule.onNodeWithTag("session_rename_save").performClick()
    assertEquals(listOf("rename:1:Retro"), calls)
  }

  @Test
  fun renameFieldExportsResourceId() {
    show()
    rule.onNodeWithTag("session_rename_1").performClick()
    rule
      .onNodeWithTag("session_rename_field", useUnmergedTree = true)
      .assert(
        hasAnyAncestor(
          SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
        ) or SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
      )
    rule
      .onNodeWithTag("session_rename_save", useUnmergedTree = true)
      .assert(
        hasAnyAncestor(
          SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
        ) or SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
      )
  }

  @Test
  fun tapCardOpensTranscript() {
    show()
    rule.onNodeWithTag("session_item_1").performClick()
    assertEquals(listOf("open:1"), calls)
  }

  @Test
  fun saveClosesDialogAndCardShowsNewTitle() {
    val list = mutableStateOf(listOf(summary))
    rule.setContent {
      DevCaptionTheme {
        SessionList(
          state = SessionsUiState(sessions = list.value),
          onQueryChange = {},
          onRename = { id, t ->
            list.value = list.value.map { if (it.id == id) it.copy(title = t) else it }
          },
          onOpen = {},
          zone = ZoneId.of("Asia/Ho_Chi_Minh"),
        )
      }
    }
    rule.onNodeWithTag("session_rename_1").performClick()
    rule.onNodeWithTag("session_rename_field").performTextClearance()
    rule.onNodeWithTag("session_rename_field").performTextInput("Demo E2E")
    rule.onNodeWithTag("session_rename_save").performClick()
    rule.onNodeWithTag("session_rename_field").assertDoesNotExist()
    rule.onNodeWithTag("session_item_1").assertTextContains("Demo E2E", substring = true)
  }

  @Test
  fun renamedTitleOnUnmergedTitleNode() {
    val list = mutableStateOf(listOf(summary))
    rule.setContent {
      DevCaptionTheme {
        SessionList(
          state = SessionsUiState(sessions = list.value),
          onQueryChange = {},
          onRename = { id, t ->
            list.value = list.value.map { if (it.id == id) it.copy(title = t) else it }
          },
          onOpen = {},
          zone = ZoneId.of("Asia/Ho_Chi_Minh"),
        )
      }
    }
    rule
      .onNodeWithTag("session_title_1", useUnmergedTree = true)
      .assertTextEquals("Sprint planning")
    rule.onNodeWithTag("session_rename_1").performClick()
    rule.onNodeWithTag("session_rename_field").performTextClearance()
    rule.onNodeWithTag("session_rename_field").performTextInput("Demo E2E")
    rule.onNodeWithTag("session_rename_save").performClick()
    rule.onNodeWithTag("session_title_1", useUnmergedTree = true).assertTextEquals("Demo E2E")
  }

  @Test
  fun renameFieldOpensFocusedWithTitleSelected() {
    show()
    rule.onNodeWithTag("session_rename_1").performClick()
    rule.waitForIdle()
    rule
      .onNodeWithTag("session_rename_field")
      .assertIsFocused()
      .assert(
        SemanticsMatcher.expectValue(
          SemanticsProperties.TextSelectionRange,
          TextRange(0, "Sprint planning".length),
        )
      )
  }

  @Test
  fun imeDoneSavesRename() {
    show()
    rule.onNodeWithTag("session_rename_1").performClick()
    rule.onNodeWithTag("session_rename_field").performTextClearance()
    rule.onNodeWithTag("session_rename_field").performTextInput("Demo E2E")
    rule.onNodeWithTag("session_rename_field").performImeAction()
    assertEquals(listOf("rename:1:Demo E2E"), calls)
    rule.onNodeWithTag("session_rename_field").assertDoesNotExist()
  }

  @Test
  fun sessions_areFlatRowsWithOneDpDividerAnd14dpInset() {
    show()
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    val search = rule.onNodeWithTag("sessions_search").getUnclippedBoundsInRoot()
    assertEquals(16.dp, search.left - root.left)
    assertEquals(16.dp, root.right - search.right)
    assertEquals(12.dp, search.top - root.top)
    val row = rule.onNodeWithTag("session_item_1").getUnclippedBoundsInRoot()
    assertEquals(root.left, row.left)
    assertEquals(root.right, row.right)
    val divider = rule.onNodeWithTag("session_divider_1", useUnmergedTree = true)
    divider.assertHeightIsEqualTo(1.dp)
    val d = divider.getUnclippedBoundsInRoot()
    assertEquals(row.bottom, d.top)
    assertEquals(14.dp, d.left - root.left)
    assertEquals(14.dp, root.right - d.right)
  }
}
