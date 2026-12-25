package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.ModelList
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelListScreenTest {
  @get:Rule val rule = createComposeRule()
  private var prefs by mutableStateOf(PrefsState())

  /** The list the screen shows, changed the way the view model does it. */
  private fun setModels(kind: ModelListKind, ids: List<String>?) {
    if (ids == null) return
    prefs =
      when (kind) {
        ModelListKind.TRANSLATE -> prefs.copy(selectedModels = ids)
        ModelListKind.VISION -> prefs.copy(visionModels = ids)
      }
  }

  private val added = mutableListOf<Pair<String, ModelListKind>>()
  private val actions =
    PrefsActions(
      onModelIdInput = { prefs = prefs.copy(modelIdInput = it) },
      onModelSheet = { prefs = prefs.copy(modelSheetOpen = it) },
      onAddTypedModel = { added += prefs.modelIdInput to it },
      onAddCatalogModel = { id, kind -> added += id to kind },
      onMoveModel = { id, up, kind -> setModels(kind, ModelList.move(prefs.models(kind), id, up)) },
      onRemoveModel = { id, kind -> setModels(kind, ModelList.remove(prefs.models(kind), id)) },
    )

  private fun show(kind: ModelListKind = ModelListKind.TRANSLATE) =
    rule.setContent { DevCaptionTheme { ModelListScreen(kind, prefs, actions) } }

  private fun row(tag: String) = rule.onNodeWithTag(tag).performScrollTo()

  private fun menu(tag: String, index: Int, action: String) {
    row("${tag}_menu_$index").performClick()
    rule.onNodeWithTag("${tag}_${action}_$index").assertIsEnabled().performClick()
    rule.onNodeWithTag("${tag}_${action}_$index").assertDoesNotExist()
  }

  /** Clicks through semantics, because a tap may miss the window of the sheet in Robolectric. */
  private fun press(tag: String) {
    rule
      .onNodeWithTag(tag)
      .performScrollTo()
      .assertIsEnabled()
      .performSemanticsAction(SemanticsActions.OnClick)
    rule.waitForIdle()
  }

  @Test
  fun rows_areNumberedWithTheirRole() {
    prefs = PrefsState(selectedModels = listOf("a:free", "b:free", "c:free"))
    show()
    rule.onNodeWithText("Dùng model số 1 trước, lỗi thì tự chuyển xuống dưới.").assertIsDisplayed()
    row("pref_model_0").assertTextEquals("1", "a:free", "Đang dùng")
    row("pref_model_1").assertTextEquals("2", "b:free", "Dự phòng")
    row("pref_model_2").assertTextEquals("3", "c:free", "Dự phòng")
  }

  @Test
  fun menu_movesAndRemoves_andTheLabelsFollow() {
    prefs = PrefsState(selectedModels = listOf("a:free", "b:free", "c:free"))
    show()
    menu("pref_model", 1, "up")
    row("pref_model_0").assertTextEquals("1", "b:free", "Đang dùng")
    row("pref_model_1").assertTextEquals("2", "a:free", "Dự phòng")
    menu("pref_model", 1, "down")
    row("pref_model_1").assertTextEquals("2", "c:free", "Dự phòng")
    row("pref_model_2").assertTextEquals("3", "a:free", "Dự phòng")
    menu("pref_model", 0, "remove")
    row("pref_model_0").assertTextEquals("1", "c:free", "Đang dùng")
    row("pref_model_1").assertTextEquals("2", "a:free", "Dự phòng")
    rule.onNodeWithTag("pref_model_2").assertDoesNotExist()
  }

  @Test
  fun visionList_usesTheSameRowsAndMenu() {
    prefs = PrefsState(visionModels = listOf("v1:free", "v2:free"))
    show(ModelListKind.VISION)
    row("pref_vision_model_0").assertTextEquals("1", "v1:free", "Đang dùng")
    row("pref_vision_model_1").assertTextEquals("2", "v2:free", "Dự phòng")
    menu("pref_vision_model", 1, "up")
    row("pref_vision_model_0").assertTextEquals("1", "v2:free", "Đang dùng")
    menu("pref_vision_model", 0, "remove")
    row("pref_vision_model_0").assertTextEquals("1", "v1:free", "Đang dùng")
    rule.onNodeWithTag("pref_vision_model_1").assertDoesNotExist()
  }

  @Test
  fun visionList_threeModelsAreNumbered_andFiveDisableAdd() {
    prefs = PrefsState(visionModels = listOf("v1:free", "v2:free", "v3:free"))
    show(ModelListKind.VISION)
    row("pref_vision_model_2").assertTextEquals("3", "v3:free", "Dự phòng")
    rule.onNodeWithTag("model_add_limit").assertDoesNotExist()
    prefs = PrefsState(visionModels = List(5) { "v$it:free" })
    rule
      .onNodeWithTag("model_add_limit")
      .assertTextEquals("Tối đa 5 model. Xoá bớt một model để thêm model khác.")
    rule.onNodeWithText("Thêm model").assertIsNotEnabled()
  }

  @Test
  fun menu_hasTheThreeActions_andDisablesWhatIsNotPossible() {
    prefs = PrefsState(selectedModels = listOf("a:free", "b:free"))
    show()
    row("pref_model_menu_0").performClick()
    rule.onNodeWithTag("pref_model_up_0").assertTextEquals("Lên trên").assertIsNotEnabled()
    rule.onNodeWithTag("pref_model_down_0").assertTextEquals("Xuống dưới").assertIsEnabled()
    rule.onNodeWithTag("pref_model_remove_0").assertTextEquals("Xoá").performClick()
    // The only model left can't move or go.
    row("pref_model_menu_0").performClick()
    for (action in listOf("up", "down", "remove")) rule
      .onNodeWithTag("pref_model_${action}_0")
      .assertIsNotEnabled()
  }

  @Test
  fun unavailableModel_isMarked() {
    prefs = PrefsState(selectedModels = listOf("a:free", "b:free"), unavailable = setOf("b:free"))
    show()
    row("pref_model_1").assertTextEquals("2", "b:free", "Dự phòng", "Không còn trên OpenRouter")
    row("pref_model_0").assertTextEquals("1", "a:free", "Đang dùng")
  }

  @Test
  fun addButton_opensTheSheet_withTheFreeListOfThatScreen() {
    prefs =
      PrefsState(
        selectedModels = listOf("a:free"),
        catalogModels = listOf("b:free", "c:free"),
        visionCatalog = listOf("v3:free"),
      )
    var kind by mutableStateOf(ModelListKind.TRANSLATE)
    rule.setContent { DevCaptionTheme { ModelListScreen(kind, prefs, actions) } }
    rule.onNodeWithTag("model_sheet").assertDoesNotExist()
    row("model_add_open").assertTextEquals("Thêm model").performClick()
    rule.onNodeWithText("Model miễn phí trên OpenRouter").assertExists()
    rule.onNodeWithTag("pref_catalog_add_0").assertTextEquals("b:free")
    press("pref_catalog_add_1")
    // The view model closes the sheet once the model is in.
    prefs = prefs.copy(modelSheetOpen = false)
    rule.onNodeWithTag("model_sheet").assertDoesNotExist()

    kind = ModelListKind.VISION
    row("model_add_open").performClick()
    rule.onNodeWithTag("pref_catalog_add_0").assertTextEquals("v3:free")
    press("pref_catalog_add_0")
    assertEquals(
      listOf("c:free" to ModelListKind.TRANSLATE, "v3:free" to ModelListKind.VISION),
      added,
    )
  }

  @Test
  fun sheet_addsByTypedId_withoutAFreeList() {
    prefs = PrefsState(visionModels = listOf("v1:free"), modelSheetOpen = true)
    show(ModelListKind.VISION)
    rule.onNodeWithText("Model miễn phí trên OpenRouter").assertDoesNotExist()
    rule.onNodeWithTag("pref_model_add").assertIsNotEnabled()
    rule.onNodeWithTag("pref_model_id_input").performTextInput("x/y")
    press("pref_model_add")
    assertEquals(listOf("x/y" to ModelListKind.VISION), added)
  }

  @Test
  fun sheet_showsWhyAModelWasNotAdded() {
    prefs = PrefsState(modelSheetOpen = true)
    show()
    rule.onNodeWithTag("pref_model_error").assertDoesNotExist()
    val texts =
      mapOf(
        ModelAddError.NotFound to "Không tìm thấy model này trên OpenRouter.",
        ModelAddError.Unverified to "Không kiểm tra được model, thử lại khi có mạng.",
        ModelAddError.AlreadyInList to "Model này đã có trong danh sách.",
        ModelAddError.ListFull to "Tối đa 5 model. Xoá bớt một model để thêm model khác.",
      )
    assertEquals(ModelAddError.entries.toSet(), texts.keys)
    texts.forEach { (error, text) ->
      prefs = prefs.copy(modelAddError = error)
      rule.onNodeWithTag("pref_model_error").assertTextEquals(text).assertIsDisplayed()
      // A node of its own, not part of the field. The sheet may focus the field when it opens, so
      // the field can also show its placeholder.
      rule
        .onNodeWithTag("pref_model_id_input")
        .assertTextContains("Thêm model theo ID")
        .assert(!hasText(text, substring = true))
    }
  }

  @Test
  fun dismissingTheSheet_tellsTheViewModel() {
    prefs = PrefsState(modelSheetOpen = true)
    show()
    rule
      .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
      .onFirst()
      .performSemanticsAction(SemanticsActions.Dismiss)
    rule.waitForIdle()
    assertFalse(prefs.modelSheetOpen)
    rule.onNodeWithTag("model_sheet").assertDoesNotExist()
  }

  @Test
  fun card_hasTheDesignInset_andThinDividersBetweenItsRows() {
    prefs = PrefsState(selectedModels = listOf("a:free", "b:free"))
    show()
    val screen = rule.onNodeWithTag("screen_settings_models").getUnclippedBoundsInRoot()
    val divider = rule.onNodeWithTag("pref_model_divider_1", useUnmergedTree = true)
    divider.assertHeightIsEqualTo(1.dp)
    val b = divider.getUnclippedBoundsInRoot()
    assertEquals(16.dp, b.left - screen.left)
    assertEquals(16.dp, screen.right - b.right)
    rule.onNodeWithTag("pref_model_divider_0", useUnmergedTree = true).assertDoesNotExist()
    rule.onNodeWithTag("pref_model_divider_2", useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun menuButtons_are48dpAndNameTheirModel() {
    prefs = PrefsState(selectedModels = listOf("a:free", "b:free"))
    show()
    for ((i, id) in listOf("a:free", "b:free").withIndex()) row("pref_model_menu_$i")
      .assertHeightIsAtLeast(48.dp)
      .assertWidthIsAtLeast(48.dp)
      .assertContentDescriptionEquals("Lên, xuống hoặc xoá $id")
  }

  private var dark by mutableStateOf(false)

  private fun showLarge(content: @Composable () -> Unit) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme(darkTheme = dark, content = content)
      }
    }

  private fun assertUncut(tag: String) {
    val texts =
      rule
        .onAllNodes(
          SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and
            (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))),
          useUnmergedTree = true,
        )
        .fetchSemanticsNodes()
    assertTrue("$tag has text", texts.isNotEmpty())
    texts.forEach { node ->
      val out = mutableListOf<TextLayoutResult>()
      node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
      val text = out.single().multiParagraph
      assertFalse("$tag drops lines", text.didExceedMaxLines)
      assertTrue("$tag text height", text.height <= node.size.height + 1f)
    }
  }

  // Real font metrics, so the measured text is the one a phone would draw.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun list_isTouchableAndUncut_atDoubleFontSize_inBothModes() {
    val long = "nvidia/nemotron-3.5-super-vl:free"
    prefs = PrefsState(selectedModels = listOf(long, "b:free"), unavailable = setOf(long))
    showLarge { ModelListScreen(ModelListKind.TRANSLATE, prefs, actions) }
    for (isDark in listOf(false, true)) {
      dark = isDark
      rule.waitForIdle()
      listOf("pref_model_0", "pref_model_1", "model_add_open").forEach(::assertUncut)
      rule.onNodeWithTag("model_add_open").assertHeightIsAtLeast(48.dp)
    }
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun sheet_isTouchableAndUncut_atDoubleFontSize_inBothModes() {
    prefs =
      PrefsState(
        catalogModels = listOf("nvidia/nemotron-3.5-super-vl:free", "b:free"),
        modelAddError = ModelAddError.Unverified,
      )
    showLarge { ModelAddSheetContent(ModelListKind.TRANSLATE, prefs, actions) }
    for (isDark in listOf(false, true)) {
      dark = isDark
      rule.waitForIdle()
      for (tag in listOf("pref_catalog_add_0", "pref_catalog_add_1", "pref_model_add")) {
        assertUncut(tag)
        rule.onNodeWithTag(tag).assertHeightIsAtLeast(48.dp)
      }
      assertUncut("pref_model_error")
    }
    rule.onNodeWithTag("pref_catalog_divider_1", useUnmergedTree = true).assertHeightIsEqualTo(1.dp)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun packScreen_isTouchableAndUncut_atDoubleFontSize_inBothModes() {
    var pack by mutableStateOf<PackState>(PackState.Downloaded)
    showLarge { OfflinePackScreen(pack, actions) }
    for (isDark in listOf(false, true)) {
      dark = isDark
      pack = PackState.Downloaded
      rule.waitForIdle()
      assertUncut("screen_settings_pack")
      rule.onNodeWithTag("pack_delete").assertHeightIsAtLeast(48.dp)
      pack = PackState.Failed
      rule.waitForIdle()
      assertUncut("screen_settings_pack")
      rule.onNodeWithTag("pack_download").assertHeightIsAtLeast(48.dp)
      pack = PackState.Downloading(62)
      rule.waitForIdle()
      assertUncut("screen_settings_pack")
    }
  }
}
