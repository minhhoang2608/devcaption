package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.ui.theme.DarkSpeakerPalette
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LightSpeakerPalette
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * On Robolectric screens 360 to 411dp wide a dialog with a focused field never idles, so the rename
 * tests use a narrower one.
 */
private const val RENAME_SCREEN = "w320dp-h640dp"

/** Taps in the bottom sheet need native graphics. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class TranscriptScreenTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()
  private val data = FakeSessionRepository.FIXTURE
  private var state by
    mutableStateOf(
      TranscriptUiState(
        loading = false,
        summary =
          data.sessions.first().let {
            SessionSummary(it.id, it.title, it.startedAtMillis, it.durationSec, 0, 0, 2)
          },
        segments = data.segments,
      )
    )

  private fun show(dark: Boolean = false, fontScale: Float = 1f, deletable: Boolean = true) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          TranscriptScreen(
            state = state,
            onQueryChange = { calls += "q:$it" },
            onRename = { calls += "rename:$it" },
            onExport = { calls += "export:${it.ext}" },
            onBack = { calls += "back" },
            zone = ZoneId.of("Asia/Ho_Chi_Minh"),
            onDelete = { calls += "delete" },
          )
        }
      }
    }

  private fun openDeleteDialog() {
    state = state.copy(canDelete = true)
    show()
    rule.onNodeWithTag("transcript_more").performClick()
    rule.onNodeWithTag("transcript_delete").performClick()
    rule.waitForIdle()
  }

  @Test
  fun deleteMenu_itemExportsResourceId() {
    state = state.copy(canDelete = true)
    show()
    rule.onNodeWithTag("transcript_more").performClick()
    rule.waitForIdle()
    assertExportsResourceId("transcript_delete")
  }

  @Test
  fun deleteDialog_buttonsExportResourceId() {
    openDeleteDialog()
    assertExportsResourceId("session_delete_confirm")
    assertExportsResourceId("session_delete_cancel")
  }

  @Test
  fun deleteMenu_opensTheDialogWithItsCopy() {
    openDeleteDialog()
    rule.onNodeWithText("Xoá phiên này?").assertIsDisplayed()
    rule.onNodeWithText("Bản ghi và tóm tắt sẽ bị xoá khỏi máy.").assertIsDisplayed()
    rule.onNodeWithTag("session_delete_cancel").assertIsDisplayed()
    rule.onNodeWithTag("session_delete_confirm").assertIsDisplayed()
    assertTrue(calls.none { it == "delete" })
  }

  @Test
  fun deleteDialog_cancelOnlyClosesIt() {
    openDeleteDialog()
    rule.onNodeWithTag("session_delete_cancel").performClick()
    rule.waitForIdle()
    rule.onNodeWithTag("session_delete_dialog").assertDoesNotExist()
    assertTrue(calls.none { it == "delete" })
  }

  @Test
  fun deleteDialog_confirmCallsOnDeleteOnce() {
    openDeleteDialog()
    rule.onNodeWithTag("session_delete_confirm").performClick()
    rule.waitForIdle()
    assertEquals(1, calls.count { it == "delete" })
  }

  @Test
  fun deleteMenu_isHiddenWhileTheSessionIsRecorded() {
    state = state.copy(canDelete = false)
    show()
    rule.onNodeWithTag("transcript_more").assertDoesNotExist()
  }

  private fun openRename() {
    show()
    rule.onNodeWithContentDescription("Đổi tên").performClick()
    rule.waitForIdle()
  }

  private fun unmerged(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true)

  private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
    val out = mutableListOf<TextLayoutResult>()
    fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
    return out.single()
  }

  private fun assertExportsResourceId(tag: String) {
    val exports =
      SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
    unmerged(tag).assert(hasAnyAncestor(exports) or exports)
  }

  @Test
  fun header_showsNameDateDurationAndSpeakerCount() {
    show()
    rule.onNodeWithTag("transcript_title").assertIsDisplayed().assertTextEquals("Sprint planning")
    rule
      .onNodeWithTag("transcript_header")
      .assertIsDisplayed()
      .assertTextEquals("01/12/2026 09:00 · 25 phút · 2 người nói")
  }

  @Test
  fun header_showsSecondsUnderAMinute_andFlooredMinutesOtherwise() {
    state = state.copy(summary = state.summary!!.copy(durationSec = 45))
    show()
    rule
      .onNodeWithTag("transcript_header")
      .assertTextEquals("01/12/2026 09:00 · 45 giây · 2 người nói")
    rule.onAllNodesWithText("0 phút", substring = true).assertCountEquals(0)
  }

  @Test
  fun header_showsTwelveMinutesFor750Seconds() {
    state = state.copy(summary = state.summary!!.copy(durationSec = 750))
    show()
    rule
      .onNodeWithTag("transcript_header")
      .assertTextEquals("01/12/2026 09:00 · 12 phút · 2 người nói")
  }

  @Test
  fun captions_haveAvatarNameTimestampAndBothTexts() {
    state = state.copy(speakerNames = mapOf(0 to "sarah"))
    show()
    unmerged("transcript_avatar_1").assertIsDisplayed()
    unmerged("transcript_avatar_1").assertWidthIsEqualTo(32.dp).assertHeightIsEqualTo(32.dp)
    avatarLetter(1).assertTextEquals("S")
    unmerged("transcript_name_1").assertIsDisplayed().assertTextEquals("sarah")
    unmerged("transcript_time_1").assertIsDisplayed().assertTextEquals("00:00")
    avatarLetter(2).assertTextEquals("2")
    unmerged("transcript_name_2").assertIsDisplayed().assertTextEquals("Người 2")
    unmerged("transcript_time_2").assertIsDisplayed().assertTextEquals("00:08")
    rule.onNodeWithText("Chúng ta triển khai lên staging vào thứ Sáu.").assertIsDisplayed()
    rule.onNodeWithText("We deploy to staging on Friday.").assertIsDisplayed()
  }

  private fun avatarLetter(id: Int) =
    rule.onNode(
      hasAnyAncestor(hasTestTag("transcript_avatar_$id")) and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),
      useUnmergedTree = true,
    )

  @Test fun speakerColours_light() = checkSpeakerColours(false, LightSpeakerPalette)

  @Test fun speakerColours_dark() = checkSpeakerColours(true, DarkSpeakerPalette)

  private fun checkSpeakerColours(dark: Boolean, palette: List<Color>) {
    // The seventh speaker gets the first colour again.
    state = state.copy(segments = data.segments.mapIndexed { i, s -> s.copy(speakerIndex = 5 + i) })
    show(dark)
    assertEquals(palette[5], unmerged("transcript_name_1").layout().layoutInput.style.color)
    assertEquals(palette[0], unmerged("transcript_name_2").layout().layoutInput.style.color)
    val colors = if (dark) darkDevCaptionColors() else lightDevCaptionColors()
    assertEquals(colors.surface, avatarLetter(1).layout().layoutInput.style.color)
  }

  @Test
  fun showsCustomAndToiSpeakerNames() {
    state = state.copy(speakerNames = mapOf(0 to "Sarah", 1 to "Tôi"))
    show()
    unmerged("transcript_name_1").assertTextEquals("Sarah")
    unmerged("transcript_name_2").assertTextEquals("Tôi")
    avatarLetter(2).assertTextEquals("T")
    rule.onNodeWithText("Người 1", substring = true).assertDoesNotExist()
  }

  @Test
  fun search_hasItsHint_forwardsTheQuery_andHighlightsTheMatch() {
    show()
    rule.onNodeWithText("Tìm trong phiên").assertIsDisplayed()
    rule.onNodeWithTag("transcript_search").performTextInput("trien")
    assertEquals(listOf("q:trien"), calls)
    state = state.copy(query = "trien", segments = data.segments.drop(1))
    rule.waitForIdle()
    rule.onNodeWithTag("transcript_segment_1").assertDoesNotExist()
    val text =
      rule
        .onNodeWithText("Chúng ta triển khai lên staging vào thứ Sáu.")
        .fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .single()
    val span = text.spanStyles.single()
    assertEquals("triển", text.text.substring(span.start, span.end))
  }

  @Test
  fun back_callsBack() {
    show()
    rule.onNodeWithTag("action_back").performClick()
    assertEquals(listOf("back"), calls)
  }

  @Test
  fun captionsAreOneCardWith16dpInset_12dpBelowTheSearch() {
    show()
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    val header = rule.onNodeWithTag("transcript_header").getUnclippedBoundsInRoot()
    val search = rule.onNodeWithTag("transcript_search").getUnclippedBoundsInRoot()
    val first = rule.onNodeWithTag("transcript_segment_1").getUnclippedBoundsInRoot()
    val second = rule.onNodeWithTag("transcript_segment_2").getUnclippedBoundsInRoot()
    assertEquals(22.dp, header.left - root.left)
    assertEquals(12.dp, search.top - header.bottom)
    for (part in listOf(search, first, second)) {
      assertEquals(16.dp, part.left - root.left)
      assertEquals(16.dp, root.right - part.right)
    }
    assertEquals(12.dp, first.top - search.bottom)
    assertEquals(first.bottom, second.top)
  }

  @Test
  fun topBarIcons_areAtLeast48dp() {
    show()
    for (tag in listOf("action_back", "transcript_rename", "transcript_export")) {
      val touch = rule.onNodeWithTag(tag).fetchSemanticsNode().touchBoundsInRoot
      assertTrue("$tag $touch", touch.width >= 48f && touch.height >= 48f)
    }
  }

  // Rename dialog.

  @Test
  @Config(qualifiers = RENAME_SCREEN)
  fun pen_opensTheRenameDialog_focusedWithTheTitleSelected() {
    openRename()
    rule.onNodeWithText("Đổi tên phiên").assertIsDisplayed()
    rule.onNodeWithText("Tiêu đề").assertIsDisplayed()
    rule
      .onNodeWithTag("session_rename_field")
      .assertIsFocused()
      .assertTextContains("Sprint planning")
      .assert(
        SemanticsMatcher.expectValue(
          SemanticsProperties.TextSelectionRange,
          TextRange(0, "Sprint planning".length),
        )
      )
    listOf("session_rename_field", "session_rename_save", "session_rename_cancel")
      .forEach(::assertExportsResourceId)
  }

  @Test
  @Config(qualifiers = RENAME_SCREEN)
  fun save_renamesAndCloses() {
    openRename()
    rule.onNodeWithTag("session_rename_field").performTextReplacement("Retro")
    rule.onNodeWithTag("session_rename_save").assertTextEquals("Lưu").performClick()
    assertEquals(listOf("rename:Retro"), calls)
    rule.onNodeWithTag("session_rename_dialog").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = RENAME_SCREEN)
  fun doneKey_renamesAndCloses() {
    openRename()
    rule.onNodeWithTag("session_rename_field").performTextReplacement("Demo E2E")
    rule.onNodeWithTag("session_rename_field").performImeAction()
    assertEquals(listOf("rename:Demo E2E"), calls)
    rule.onNodeWithTag("session_rename_dialog").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = RENAME_SCREEN)
  fun emptyTitle_cannotBeSaved() {
    openRename()
    rule.onNodeWithTag("session_rename_save").assertIsEnabled()
    rule.onNodeWithTag("session_rename_field").performTextClearance()
    rule.onNodeWithTag("session_rename_save").assertIsNotEnabled()
    rule.onNodeWithTag("session_rename_field").performImeAction()
    rule.onNodeWithTag("session_rename_dialog").assertIsDisplayed()
    assertTrue(calls.isEmpty())
  }

  @Test
  @Config(qualifiers = RENAME_SCREEN)
  fun cancel_closesWithoutRenaming() {
    openRename()
    rule.onNodeWithTag("session_rename_field").performTextReplacement("Retro")
    rule.onNodeWithTag("session_rename_cancel").assertTextEquals("Huỷ").performClick()
    rule.onNodeWithTag("session_rename_dialog").assertDoesNotExist()
    assertTrue(calls.isEmpty())
  }

  @Test
  @Config(qualifiers = RENAME_SCREEN)
  fun renameDialog_buttonsAreReachableAtDoubleFontSize() {
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme { SessionRenameContent("Sprint planning", { calls += it }, {}) }
      }
    }
    rule.onNodeWithTag("session_rename_cancel").performScrollTo().assertHeightIsAtLeast(48.dp)
    rule.onNodeWithTag("session_rename_save").assertHeightIsAtLeast(48.dp).performClick()
    assertEquals(listOf("Sprint planning"), calls)
  }

  // Export sheet.

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun share_opensTheExportSheetWithBothFormats() {
    show()
    rule.onNodeWithContentDescription("Xuất").performClick()
    rule.onNodeWithText("Xuất transcript").assertIsDisplayed()
    rule
      .onNodeWithTag("transcript_export_txt")
      .assertIsDisplayed()
      .assertTextEquals("Văn bản .txt", "Dán vào chat, email")
      .assertHeightIsAtLeast(64.dp)
    rule
      .onNodeWithTag("transcript_export_md")
      .assertIsDisplayed()
      .assertTextEquals("Markdown .md", "Dán vào wiki, ticket")
      .assertHeightIsAtLeast(64.dp)
    assertExportsResourceId("transcript_export_txt")
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun eachFormat_isForwarded_andClosesTheSheet() {
    show()
    for (ext in listOf("txt", "md")) {
      rule.onNodeWithTag("transcript_export").performClick()
      rule.onNodeWithTag("transcript_export_$ext").performClick()
      rule.onNodeWithTag("transcript_export_sheet").assertDoesNotExist()
    }
    assertEquals(listOf("export:txt", "export:md"), calls)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun doubleFontSize_cutsNoText_andTheLastCaptionIsReachable() {
    show(fontScale = 2f)
    rule.onNodeWithTag("transcript_list").performScrollToNode(hasTestTag("transcript_segment_2"))
    rule.onNodeWithTag("transcript_segment_2").assertIsDisplayed()
    val texts =
      rule
        .onAllNodes(
          SemanticsMatcher("text of the second caption") {
            it.config.getOrNull(SemanticsActions.GetTextLayoutResult) != null
          } and hasAnyAncestor(hasTestTag("transcript_segment_2")),
          useUnmergedTree = true,
        )
        .fetchSemanticsNodes()
    // Avatar, name, time, Vietnamese, English.
    assertEquals(5, texts.size)
    texts.forEach { node ->
      val out = mutableListOf<TextLayoutResult>()
      node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
      val text = node.config[SemanticsProperties.Text].joinToString()
      val paragraph = out.single().multiParagraph
      assertFalse("$text loses lines", paragraph.didExceedMaxLines)
      assertTrue("$text height", paragraph.height <= node.size.height + 1f)
      assertTrue("$text longest word", paragraph.minIntrinsicWidth <= node.size.width + 1f)
    }
  }
}
