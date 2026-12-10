package io.github.minhhoang2608.devcaption.ui.glossary

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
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

  @Test
  fun narrowWidth_showsSearchAndThreeButtonsWithUsableSearch() {
    rule.setContent {
      DevCaptionTheme {
        Box(Modifier.width(360.dp)) { GlossaryScreen(GlossaryUiState(), SnackbarHostState(), {}) }
      }
    }
    rule.onNodeWithTag("glossary_search").assertIsDisplayed().assertWidthIsAtLeast(200.dp)
    for (tag in listOf("glossary_add", "glossary_import", "glossary_export")) {
      rule.onNodeWithTag(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }
    rule.onNodeWithText("Nhập CSV").assertIsDisplayed()
    rule.onNodeWithText("Xuất CSV").assertIsDisplayed()
  }

  @Test
  fun importMessage_formatsExactVietnameseCopy() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    assertEquals(
      "Đã nhập 12 thuật ngữ (3 cập nhật)",
      importMessage(ctx, GlossaryEffect.ImportDone(12, 3, 0)),
    )
    assertEquals(
      "Đã nhập 12 thuật ngữ (3 cập nhật), bỏ qua 2 dòng lỗi",
      importMessage(ctx, GlossaryEffect.ImportDone(12, 3, 2)),
    )
    assertEquals(
      "Đã nhập 0 thuật ngữ (0 cập nhật)",
      importMessage(ctx, GlossaryEffect.ImportDone(0, 0, 0)),
    )
  }
}
