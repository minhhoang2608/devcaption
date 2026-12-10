package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GlossaryScreenTest {
  @get:Rule val rule = createComposeRule()

  private val events = mutableListOf<GlossaryEvent>()
  private val clicks = mutableListOf<String>()

  private fun show(state: GlossaryUiState) =
    rule.setContent {
      DevCaptionTheme {
        GlossaryScreen(
          state,
          SnackbarHostState(),
          { events += it },
          onImportClick = { clicks += "import" },
          onExportClick = { clicks += "export" },
        )
      }
    }

  @Test
  fun rows_showTermMeaningNoteAndLabel() {
    show(
      GlossaryUiState(
        entries =
          listOf(
            GlossaryEntry(1, "deploy", "triển khai", true, "động từ"),
            GlossaryEntry(2, "build", "bản dựng", false),
          )
      )
    )
    rule.onNodeWithText("deploy").assertIsDisplayed()
    rule.onNodeWithText("triển khai · động từ").assertIsDisplayed()
    rule.onNodeWithText("Giữ EN").assertIsDisplayed()
    rule.onNodeWithText("Dịch VI").assertIsDisplayed()
  }

  @Test
  fun emptyResult_showsMessage() {
    show(GlossaryUiState(query = "zzz"))
    rule.onNodeWithText("Không tìm thấy thuật ngữ").assertIsDisplayed()
  }

  @Test
  fun editor_showsErrorAndSendsSave() {
    show(GlossaryUiState(editor = EditorState(error = EditorError.EMPTY_TERM)))
    rule.onNodeWithText("Thuật ngữ không được để trống").assertIsDisplayed()
    rule.onNodeWithTag("editor_save").performSemanticsAction(SemanticsActions.OnClick)
    assertEquals(GlossaryEvent.Save, events.last())
  }

  @Test
  fun csvButtons_showLabelsAndCallBack() {
    show(GlossaryUiState())
    rule.onNodeWithText("Nhập CSV").assertIsDisplayed()
    rule.onNodeWithText("Xuất CSV").assertIsDisplayed()
    rule.onNodeWithTag("glossary_import").performSemanticsAction(SemanticsActions.OnClick)
    rule.onNodeWithTag("glossary_export").performSemanticsAction(SemanticsActions.OnClick)
    assertEquals(listOf("import", "export"), clicks)
  }
}
