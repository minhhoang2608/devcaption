package io.github.minhhoang2608.devcaption.ui.glossary

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GlossaryScreenTest {
  @get:Rule val rule = createComposeRule()

  private val events = mutableListOf<GlossaryEvent>()
  private val clicks = mutableListOf<String>()

  /** [undoMessage] shows the snackbar with "Hoàn tác" until it is dismissed. */
  private fun show(
    state: GlossaryUiState,
    dark: Boolean = false,
    fontScale: Float = 1f,
    undoMessage: String? = null,
    csvSheetOpen: Boolean = false,
  ) {
    val host = SnackbarHostState()
    rule.setContent {
      val density = Density(LocalDensity.current.density, fontScale)
      CompositionLocalProvider(LocalDensity provides density) {
        DevCaptionTheme(darkTheme = dark) {
          GlossaryScreen(
            state,
            host,
            { events += it },
            csvSheetOpen = csvSheetOpen,
            onCsvSheetDismiss = { clicks += "dismiss" },
            onImportClick = { clicks += "import" },
            onExportClick = { clicks += "export" },
          )
        }
      }
      undoMessage?.let { LaunchedEffect(host) { host.showSnackbar(it, "Hoàn tác") } }
    }
    rule.waitForIdle()
  }

  private fun bounds(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

  /** The whole node is on the screen, not only a part of it. */
  private fun assertFullyOnScreen(tag: String) {
    rule.onNodeWithTag(tag).assertIsDisplayed()
    val node = bounds(tag)
    val screen = bounds("screen_glossary")
    assertTrue("$tag: $node", node.left >= screen.left && node.right <= screen.right)
    assertTrue("$tag: $node", node.top >= screen.top && node.bottom <= screen.bottom)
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
    // A row is one node for TalkBack: term, meaning and label together.
    rule
      .onNode(hasText("deploy") and hasText("triển khai · động từ") and hasText("Giữ EN"))
      .assertIsDisplayed()
    rule.onNode(hasText("build") and hasText("bản dựng") and hasText("Dịch VI")).assertIsDisplayed()
  }

  @Test
  fun emptyResult_showsMessage() {
    show(GlossaryUiState(query = "zzz", noResultQuery = "zzz"))
    rule.onNodeWithText("Không tìm thấy thuật ngữ").assertIsDisplayed()
  }

  @Test
  fun csvSheet_showsBothActionsWithTheTotalCount() {
    // The count is the whole glossary, not the filtered list.
    show(three.copy(totalCount = 152), csvSheetOpen = true)
    rule.onNodeWithText("Bảng thuật ngữ").assertIsDisplayed()
    rule
      .onNodeWithTag("glossary_import")
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
      .assertTextEquals("Nhập CSV", "Trùng thuật ngữ thì cập nhật")
    rule
      .onNodeWithTag("glossary_export")
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
      .assertTextEquals("Xuất CSV", "152 thuật ngữ")
  }

  @Test
  // The sheet is clipped to a path: without native graphics every touch in it misses.
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun csvActions_closeTheSheetAndCallBack() {
    show(three, csvSheetOpen = true)
    rule.onNodeWithTag("glossary_import").performClick()
    assertEquals(listOf("dismiss", "import"), clicks)
    clicks.clear()
    rule.onNodeWithTag("glossary_export").performClick()
    assertEquals(listOf("dismiss", "export"), clicks)
  }

  @Test
  fun list_hasNoCsvButtons() {
    show(three)
    rule.onNodeWithTag("glossary_import").assertDoesNotExist()
    rule.onNodeWithTag("glossary_export").assertDoesNotExist()
  }

  @Test
  fun narrowWidth_showsAddAndUsableSearch() {
    rule.setContent {
      DevCaptionTheme {
        Box(Modifier.width(360.dp)) { GlossaryScreen(GlossaryUiState(), SnackbarHostState(), {}) }
      }
    }
    rule.onNodeWithTag("glossary_search").assertIsDisplayed().assertWidthIsAtLeast(200.dp)
    rule.onNodeWithTag("glossary_add").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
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
    val colors = lightDevCaptionColors()
    assertEquals(
      scheme.primaryContainer to Color(0xFF123F94),
      glossaryTagColors(true, scheme, colors),
    )
  }

  @Test
  fun tagColors_translateViUsesContainerAlt_light() {
    assertEquals(
      Color(0xFFD9D6FF) to Color(0xFF3A349C),
      glossaryTagColors(false, lightDevCaptionScheme(), lightDevCaptionColors()),
    )
  }

  @Test
  fun tagColors_translateViUsesContainerAlt_dark() {
    assertEquals(
      Color(0xFF38387A) to Color(0xFFDEDDFF),
      glossaryTagColors(false, darkDevCaptionScheme(), darkDevCaptionColors()),
    )
  }

  @Test
  fun tagColors_keepEnglishDark() {
    assertEquals(
      Color(0xFF1E427A) to Color(0xFFD3E6FF),
      glossaryTagColors(true, darkDevCaptionScheme(), darkDevCaptionColors()),
    )
  }

  @Test
  fun divider_lightIsDce5f2() {
    assertEquals(Color(0xFFDCE5F2), lightDevCaptionColors().divider)
  }

  @Test
  fun rows_haveOneDpDividersBetweenThem() {
    show(three)
    rule.onNodeWithTag("glossary_divider_1").assertDoesNotExist()
    for (id in 2..3) rule.onNodeWithTag("glossary_divider_$id").assertHeightIsEqualTo(1.dp)
  }

  @Test
  fun addButton_floatsAtBottomRight_andOpensTheEditor() {
    show(three)
    val screen = bounds("screen_glossary")
    val add = bounds("glossary_add")
    assertEquals(16f, (screen.right - add.right).value, 0.5f)
    assertEquals(14f, (screen.bottom - add.bottom).value, 0.5f)
    rule.onNodeWithTag("glossary_add").assertHeightIsAtLeast(56.dp).assertTextEquals("Thêm")
    rule.onNodeWithTag("glossary_add").performClick()
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.AddClicked), events)
  }

  @Test
  fun undo_doesNotCoverTheAddButton() {
    show(three, undoMessage = "Đã xoá on-call")
    rule.onNodeWithText("Đã xoá on-call").assertIsDisplayed()
    rule.onNodeWithText("Hoàn tác").assertIsDisplayed()
    assertFullyOnScreen("glossary_add")
    assertFullyOnScreen("glossary_snackbar")
    assertTrue(bounds("glossary_add").bottom < bounds("glossary_snackbar").top)
    // A real touch: it would miss if anything lay on top.
    rule.onNodeWithTag("glossary_add").performClick()
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.AddClicked), events)
  }

  @Test
  fun undo_doesNotCoverTheNoResultButton() {
    show(GlossaryUiState(noResultQuery = "foobar"), undoMessage = "Đã xoá foobar")
    rule.onNodeWithTag("glossary_add_query").performScrollTo()
    assertTrue(bounds("glossary_add_query").bottom <= bounds("glossary_snackbar").top)
  }

  @Test
  fun searchField_showsTheTotalCount_andSendsTheText() {
    show(GlossaryUiState(totalCount = 150))
    rule.onNodeWithText("Tìm trong 150 thuật ngữ").assertIsDisplayed()
    rule.onNodeWithTag("glossary_search").performTextInput("api")
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.QueryChanged("api")), events)
  }

  @Test
  fun searchField_hasADescriptionOnlyWhileEmpty() {
    var query by mutableStateOf("")
    rule.setContent { DevCaptionTheme { GlossarySearchField(query, 150, { query = it }) } }
    rule.onNodeWithTag("glossary_search").assertContentDescriptionEquals("Tìm trong 150 thuật ngữ")
    rule.onNodeWithTag("glossary_search").performTextInput("api")
    // TalkBack must read the typed text, not the hint.
    rule
      .onNodeWithTag("glossary_search")
      .assertTextEquals("api")
      .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
  }

  @Test
  fun filterChips_showTheSelection_andSendChanges() {
    show(three.copy(filter = GlossaryFilter.KEEP_EN))
    rule.onNodeWithTag("glossary_filter_all").assertTextEquals("Tất cả").assertIsNotSelected()
    rule.onNodeWithTag("glossary_filter_keep_en").assertTextEquals("Giữ EN").assertIsSelected()
    rule
      .onNodeWithTag("glossary_filter_translate_vi")
      .assertTextEquals("Dịch VI")
      .assertIsNotSelected()
      .performClick()
    rule.onNodeWithTag("glossary_filter_all").performClick()
    assertEquals(
      listOf<GlossaryEvent>(
        GlossaryEvent.FilterChanged(GlossaryFilter.TRANSLATE_VI),
        GlossaryEvent.FilterChanged(GlossaryFilter.ALL),
      ),
      events,
    )
  }

  @Test
  fun noResult_offersToAddTheQuery() {
    show(GlossaryUiState(query = "foobar", totalCount = 150, noResultQuery = "foobar"))
    rule.onNodeWithText("Không tìm thấy thuật ngữ").assertIsDisplayed()
    rule.onNodeWithText("Thêm “foobar” để app dịch đúng ý bạn từ lần sau.").assertIsDisplayed()
    rule.onNodeWithTag("glossary_add").assertDoesNotExist()
    rule.onNodeWithTag("glossary_filter_all").assertDoesNotExist()
    rule.onNodeWithText("Thêm “foobar”").assertHeightIsAtLeast(48.dp).performClick()
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.AddTermClicked("foobar")), events)
  }

  @Test
  fun noResultBecauseOfAFilter_keepsTheFilters() {
    show(GlossaryUiState(noResultQuery = "deploy", filter = GlossaryFilter.TRANSLATE_VI))
    rule.onNodeWithTag("glossary_filter_translate_vi").assertIsDisplayed().assertIsSelected()
    rule.onNodeWithTag("glossary_filter_all").performClick()
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.FilterChanged(GlossaryFilter.ALL)), events)
  }

  @Test
  fun emptyGlossary_showsMessage_andTheAddButton() {
    show(GlossaryUiState())
    rule.onNodeWithTag("glossary_empty").assertIsDisplayed()
    assertFullyOnScreen("glossary_add")
  }

  @Test
  fun touchTargets_areAtLeast48dp() {
    show(three)
    listOf(
        "glossary_search",
        "glossary_filter_all",
        "glossary_filter_keep_en",
        "glossary_filter_translate_vi",
        "glossary_add",
      )
      .forEach { rule.onNodeWithTag(it).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp) }
  }

  @Test
  fun rowsHaveNoTrashIcon() {
    show(three)
    rule.onAllNodes(hasTestTag("glossary_delete_1")).assertCountEquals(0)
    rule.onAllNodes(hasContentDescription("Xoá")).assertCountEquals(0)
  }

  @Test
  fun rowHasDeleteCustomAction() {
    show(three)
    val actions =
      rule
        .onNode(
          hasAnyAncestor(hasTestTag("glossary_row_1")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)
        )
        .fetchSemanticsNode()
        .config[SemanticsActions.CustomActions]
    val delete = actions.single { it.label == "Xoá" }
    rule.runOnIdle { delete.action() }
    rule.waitForIdle()
    assertTrue(events.any { it is GlossaryEvent.Delete && it.entry.id == 1L })
  }

  @Test
  fun chipColors_followTheMode() {
    listOf(lightDevCaptionScheme(), darkDevCaptionScheme()).forEach { scheme ->
      assertEquals(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        filterChipColors(true, scheme),
      )
      assertEquals(scheme.surface to scheme.onSurface, filterChipColors(false, scheme))
    }
    assertNotEquals(
      filterChipColors(true, lightDevCaptionScheme()),
      filterChipColors(true, darkDevCaptionScheme()),
    )
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun largeFont_dark_listStaysUsable() {
    show(three, dark = true, fontScale = 2f, undoMessage = "Đã xoá on-call")
    assertFullyOnScreen("glossary_search")
    assertFullyOnScreen("glossary_add")
    assertFullyOnScreen("glossary_snackbar")
    assertTrue(bounds("glossary_add").bottom < bounds("glossary_snackbar").top)
    // The label moves below the text, so the term keeps most of the row.
    rule.onNodeWithTag("glossary_list").performScrollToIndex(0)
    val row = bounds("glossary_row_1")
    val label =
      rule
        .onNode(
          hasText("Giữ EN") and hasAnyAncestor(hasTestTag("glossary_row_1")),
          useUnmergedTree = true,
        )
        .getUnclippedBoundsInRoot()
    val term = rule.onNodeWithText("deploy", useUnmergedTree = true).getUnclippedBoundsInRoot()
    assertTrue(label.top >= term.bottom)
    assertTrue(label.right <= row.right && label.bottom <= row.bottom)
    rule.onNodeWithTag("glossary_filter_translate_vi").performScrollTo().performClick()
    assertEquals(
      listOf<GlossaryEvent>(GlossaryEvent.FilterChanged(GlossaryFilter.TRANSLATE_VI)),
      events,
    )
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun largeFont_dark_noResultButtonIsReachable() {
    show(GlossaryUiState(noResultQuery = "foobar"), dark = true, fontScale = 2f)
    rule.onNodeWithTag("glossary_add_query").performScrollTo()
    assertFullyOnScreen("glossary_add_query")
    rule.onNodeWithTag("glossary_add_query").performClick()
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.AddTermClicked("foobar")), events)
  }

  @Test
  fun content_hasDesignInset_16dpSides_8dpTop() {
    show(three)
    val screen = bounds("screen_glossary")
    val search = bounds("glossary_search")
    assertEquals(8.dp, search.top - screen.top)
    listOf(search, bounds("glossary_row_1")).forEach {
      assertEquals(16.dp, it.left - screen.left)
      assertEquals(16.dp, screen.right - it.right)
    }
  }
}
