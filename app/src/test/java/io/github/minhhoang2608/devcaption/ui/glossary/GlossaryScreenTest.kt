package io.github.minhhoang2608.devcaption.ui.glossary

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LightTermBg
import io.github.minhhoang2608.devcaption.ui.theme.LightTermFg
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

  private val three =
    GlossaryUiState(
      entries =
        listOf(
          GlossaryEntry(1, "deploy", "triển khai", true),
          GlossaryEntry(2, "build", "bản dựng", false),
          GlossaryEntry(3, "commit", "commit", true),
        )
    )

  @Test
  fun tagColors_keepEnglishUsesOnPrimaryContainer() {
    val scheme = lightDevCaptionScheme()
    val colors = DevCaptionColors(LightTermBg, LightTermFg)
    assertEquals(
      scheme.primaryContainer to Color(0xFF006B44),
      glossaryTagColors(true, scheme, colors),
    )
    assertEquals(LightTermBg to LightTermFg, glossaryTagColors(false, scheme, colors))
  }

  @Test
  fun rowDivider_lightIsEceeed() {
    assertEquals(Color(0xFFECEEED), DevCaptionColors(LightTermBg, LightTermFg).rowDivider)
  }

  @Test
  fun rows_haveOneDpDividers() {
    show(three)
    for (id in 1..3) rule.onNodeWithTag("glossary_divider_$id").assertHeightIsEqualTo(1.dp)
  }

  @Test
  fun actionRow_isBelowList() {
    show(three)
    val lastBottom = rule.onNodeWithTag("glossary_row_3").getUnclippedBoundsInRoot().bottom
    val addTop = rule.onNodeWithTag("glossary_add").getUnclippedBoundsInRoot().top
    assertTrue(addTop >= lastBottom)
  }

  @Test
  fun actionRow_isBelowEmptyMessage() {
    show(GlossaryUiState())
    val emptyTop = rule.onNodeWithTag("glossary_empty").getUnclippedBoundsInRoot().top
    val addTop = rule.onNodeWithTag("glossary_add").getUnclippedBoundsInRoot().top
    assertTrue(addTop > emptyTop)
  }

  @Test
  fun actionPills_shareSameStyleAndSize() {
    show(three)
    val h =
      listOf("glossary_add", "glossary_import", "glossary_export").map {
        rule.onNodeWithTag(it).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithTag(it).getUnclippedBoundsInRoot().let { b -> b.bottom - b.top }
      }
    assertEquals(1, h.toSet().size)
    rule.onNodeWithTag("glossary_add").performSemanticsAction(SemanticsActions.OnClick)
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.AddClicked), events)
  }

  @Test
  fun content_hasDesignInset_14dpSides_12dpTop() {
    show(three)
    val screen = rule.onNodeWithTag("screen_glossary").getUnclippedBoundsInRoot()
    val search = rule.onNodeWithTag("glossary_search").getUnclippedBoundsInRoot()
    assertEquals(14.dp, search.left - screen.left)
    assertEquals(14.dp, screen.right - search.right)
    assertEquals(12.dp, search.top - screen.top)
    val divider = rule.onNodeWithTag("glossary_divider_1").getUnclippedBoundsInRoot()
    assertEquals(14.dp, divider.left - screen.left)
    assertEquals(14.dp, screen.right - divider.right)
    assertEquals(
      14.dp,
      rule.onNodeWithTag("glossary_add").getUnclippedBoundsInRoot().left - screen.left,
    )
    assertEquals(
      14.dp,
      screen.right - rule.onNodeWithTag("glossary_export").getUnclippedBoundsInRoot().right,
    )
  }
}
