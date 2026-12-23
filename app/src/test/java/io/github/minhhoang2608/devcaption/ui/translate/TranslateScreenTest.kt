package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// Tall screen: the image buttons (#381) push the result box below the default 470 dp fold.
@Config(sdk = [34], qualifiers = "w411dp-h1200dp")
class TranslateScreenTest {
  @get:Rule val rule = createComposeRule()

  private fun show(
    state: TranslateUiState,
    snackbar: SnackbarHostState = SnackbarHostState(),
    onErrorDismiss: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    dark: Boolean = false,
    onKeep: (Boolean) -> Unit = {},
    onFavorite: () -> Unit = {},
    onSwap: () -> Unit = {},
    onTakePhoto: () -> Unit = {},
    onPickImage: () -> Unit = {},
  ) =
    rule.setContent {
      DevCaptionTheme(darkTheme = dark) {
        TranslateScreen(
          state,
          snackbar,
          {},
          {},
          onSwap,
          {},
          onErrorDismiss,
          onOpenSettings,
          onKeep,
          onFavorite,
          onTakePhoto = onTakePhoto,
          onPickImage = onPickImage,
        )
      }
    }

  @Test
  fun imageButtons_areShownAndCallBack() {
    var photo = 0
    var pick = 0
    show(TranslateUiState(), onTakePhoto = { photo++ }, onPickImage = { pick++ })
    rule.onNodeWithTag("translate_input").assertExists()
    rule.onNodeWithTag("translate_take_photo").assertExists().performClick()
    rule.onNodeWithTag("translate_pick_image").assertExists().performClick()
    assertEquals(1, photo)
    assertEquals(1, pick)
  }

  @Test
  fun showsUsageAndSource() {
    show(
      TranslateUiState(
        input = "x",
        result = "kết quả",
        source = TranslationSource.OPENROUTER,
        usage = UsageToday(3, 997),
      )
    )
    rule.onNodeWithText("Hôm nay: 3 lượt").assertIsDisplayed()
    rule.onNodeWithText("Còn 997").assertIsDisplayed()
    rule.onNodeWithText("OpenRouter · free").assertIsDisplayed()
    rule.onNodeWithText("kết quả").assertIsDisplayed()
    rule.onNodeWithTag("translate_button").assertIsEnabled()
  }

  @Test
  fun usageBar_mergedTextMatchesHomNay() {
    show(TranslateUiState(input = "x", usage = UsageToday(3, 997)))
    val texts =
      rule
        .onNodeWithTag("translate_usage", useUnmergedTree = false)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.Text)
        .orEmpty()
        .joinToString(" ") { it.text }
    assertTrue(texts, Regex("Hôm nay: .*").containsMatchIn(texts))
  }

  @Test
  fun usageBar_linesUpWithContent14dpInset() {
    show(TranslateUiState(input = "x", usage = UsageToday(3, 997)))
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    // The bar's tag sits inside its own 10dp text padding, so its edge is 14dp + 10dp in.
    val bar = rule.onNodeWithTag("translate_usage").getUnclippedBoundsInRoot()
    assertEquals(24.dp, bar.left - root.left)
    assertEquals(24.dp, root.right - bar.right)
  }

  @Test
  fun translateDisabledWhenInputEmpty() {
    show(TranslateUiState())
    rule.onNodeWithTag("translate_button").assertIsNotEnabled()
  }

  @Test
  fun errorBarShowsMessage() {
    show(TranslateUiState(input = "x", error = TranslateErrorKind.NO_CREDIT))
    rule.onNodeWithText("Hết credit OpenRouter.").assertIsDisplayed()
  }

  @Test
  fun packMissing_showsSettingsAction() {
    var opened = false
    show(
      TranslateUiState(input = "x", error = TranslateErrorKind.PACK_MISSING),
      onOpenSettings = { opened = true },
    )
    rule.onNodeWithText("Chưa tải gói dịch offline.").assertIsDisplayed()
    rule.onNodeWithTag("translate_error_settings").performClick()
    assertTrue(opened)
  }

  @Test
  fun packMissing_settingsActionIsPillInsideBannerInset() {
    show(TranslateUiState(input = "x", error = TranslateErrorKind.PACK_MISSING))
    val banner = rule.onNodeWithTag("translate_error").getUnclippedBoundsInRoot()
    val action = rule.onNodeWithTag("translate_error_settings").getUnclippedBoundsInRoot()
    assertEquals(14.dp, banner.right - action.right)
    rule.onNodeWithTag("translate_error_settings").assertHasClickAction()
  }

  @Test
  fun mlkitResult_showsOfflineLabel() {
    show(TranslateUiState(input = "x", result = "y", source = TranslationSource.MLKIT))
    rule.onNodeWithText("ML Kit · offline").assertIsDisplayed()
  }

  @Test
  fun networkError_keepsScreenUsableAndDismissesOnTap() {
    var dismissed = false
    show(
      TranslateUiState(input = "x", error = TranslateErrorKind.NETWORK),
      onErrorDismiss = { dismissed = true },
    )
    rule.onNodeWithText("Lỗi mạng, thử lại sau.").assertIsDisplayed()
    rule.onNodeWithTag("translate_input").assertIsEnabled()
    rule.onNodeWithTag("translate_button").assertIsEnabled()
    rule.onAllNodes(isDialog()).assertCountEquals(0)
    rule.onNodeWithTag("translate_error_settings").assertDoesNotExist()
    rule.onNodeWithTag("translate_error").performClick()
    assertTrue(dismissed)
  }

  @Test
  fun invalidKeyWarning_isShown() {
    show(TranslateUiState(input = "x", result = "y", warning = TranslateWarning.InvalidKey))
    rule.onNodeWithTag("translate_warning").assertIsDisplayed()
  }

  @Test
  fun noModelAvailableWarning_showsExactText() {
    show(TranslateUiState(input = "x", result = "y", warning = TranslateWarning.NoModelAvailable))
    rule.onNodeWithTag("translate_warning").assertIsDisplayed()
    rule
      .onNodeWithText("Không còn model OpenRouter nào dùng được, kiểm tra Cài đặt.")
      .assertIsDisplayed()
  }

  private val text = "Cần rollback deploy trước khi merge."

  private fun resultText() =
    rule
      .onNodeWithTag("translate_result")
      .fetchSemanticsNode()
      .config
      .getOrNull(SemanticsProperties.Text)!!
      .first()

  /** Kept terms are plain text like the rest of the result (#319), in light and dark mode. */
  private fun assertTermsArePlain(dark: Boolean) {
    show(TranslateUiState(result = text, keepTerms = true), dark = dark)
    assertTrue(resultText().spanStyles.isEmpty())
  }

  @Test fun keptTermsArePlainText_light() = assertTermsArePlain(false)

  @Test fun keptTermsArePlainText_dark() = assertTermsArePlain(true)

  @Test
  fun toggleShowsStateAndCallsBack() {
    val calls = mutableListOf<Boolean>()
    show(TranslateUiState(keepTerms = true), onKeep = { calls += it })
    rule.onNodeWithText("Giữ thuật ngữ: bật").assertIsDisplayed()
    rule.onNodeWithTag("translate_keep_terms").assertIsOn().performClick()
    assertEquals(listOf(false), calls)
  }

  @Test
  fun toggleOffState() {
    show(TranslateUiState(keepTerms = false))
    rule.onNodeWithText("Giữ thuật ngữ: tắt").assertIsDisplayed()
    rule.onNodeWithTag("translate_keep_terms").assertIsOff()
  }

  @Test
  fun resultRowShowsThreePillsAndFavoriteCallsBack() {
    var taps = 0
    show(TranslateUiState(input = "x", result = "kết quả", historyId = 3), onFavorite = { taps++ })
    rule.onNodeWithText("Sao chép").assertIsDisplayed()
    rule.onNodeWithText("Yêu thích").assertIsDisplayed()
    rule.onNodeWithText("Giữ thuật ngữ: bật").assertIsDisplayed()
    rule.onNodeWithTag("translate_favorite").assertIsOff().assertIsEnabled().performClick()
    assertEquals(1, taps)
  }

  @Test
  fun favoritePill_showsOnState() {
    show(TranslateUiState(input = "x", result = "kết quả", historyId = 3, favorite = true))
    rule.onNodeWithTag("translate_favorite").assertIsOn()
  }

  @Test
  fun favoritePill_disabledWhenResultNotSaved() {
    show(TranslateUiState(input = "x", result = "kết quả"))
    rule.onNodeWithTag("translate_favorite").assertIsNotEnabled()
  }

  @Test
  fun pillsKeepA48dpTouchTarget() {
    show(TranslateUiState(input = "x", result = "kết quả", historyId = 3))
    listOf("translate_copy", "translate_favorite", "translate_keep_terms").forEach {
      rule.onNodeWithTag(it).assertTouchHeightIsEqualTo(48.dp)
    }
  }

  private fun layoutStyle(node: SemanticsNodeInteraction): TextStyle {
    val layouts = mutableListOf<TextLayoutResult>()
    node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
    return layouts.first().layoutInput.style
  }

  private fun fontSizeOf(tag: String): TextUnit =
    layoutStyle(rule.onNodeWithTag(tag, useUnmergedTree = true)).fontSize

  @Test
  fun inputAndResultUse14sp() {
    show(TranslateUiState(input = "Deploy failed.", result = "Deploy bị lỗi."))
    assertEquals(15.sp, fontSizeOf("translate_input"))
    assertEquals(15.sp, fontSizeOf("translate_result"))
  }

  private val codeText = "Pipeline bị lỗi khi chạy `npm ci` trên runner staging."

  private fun assertCodeSpan(dark: Boolean, bg: Color) {
    show(TranslateUiState(result = codeText), dark = dark)
    val styles = resultText().spanStyles
    assertEquals(1, styles.size)
    val code = styles.single()
    assertEquals("`npm ci`", codeText.substring(code.start, code.end))
    assertEquals(FontFamily.Monospace, code.item.fontFamily)
    assertEquals(12.sp, code.item.fontSize)
    assertEquals(bg, code.item.background)
  }

  @Test fun inlineCode_lightUsesCodeBg() = assertCodeSpan(false, Color(0xFFEEF3FB))

  @Test fun inlineCode_darkUsesCodeBg() = assertCodeSpan(true, Color(0xFF101829))

  @Test
  fun inlineCodeStyledButTermsNot() {
    val text = "Cần rollback trước khi chạy `npm ci`."
    show(TranslateUiState(result = text))
    val styles = resultText().spanStyles
    assertEquals(listOf("`npm ci`"), styles.map { text.substring(it.start, it.end) })
    assertEquals(FontFamily.Monospace, styles.single().item.fontFamily)
  }

  private fun showEngine(state: TranslateUiState, onEngine: (TextEngine) -> Unit) =
    rule.setContent {
      DevCaptionTheme {
        TranslateScreen(
          state,
          SnackbarHostState(),
          {},
          {},
          {},
          {},
          {},
          {},
          {},
          onTextEngineChange = onEngine,
        )
      }
    }

  @Test
  fun engineSelector_showsPickAndCallsBack() {
    val picks = mutableListOf<TextEngine>()
    showEngine(TranslateUiState(textEngine = TextEngine.OPENROUTER)) { picks += it }
    rule.onNodeWithText("Dịch bằng").assertIsDisplayed()
    rule.onNodeWithText("ML Kit (offline)").assertIsDisplayed()
    rule.onNodeWithTag("translate_engine_openrouter").assertIsSelected()
    rule.onNodeWithTag("translate_engine_mlkit").assertIsNotSelected().performClick()
    assertEquals(listOf(TextEngine.MLKIT), picks)
  }

  @Test
  fun engineSelector_lockedByOfflineOnly() {
    val picks = mutableListOf<TextEngine>()
    showEngine(TranslateUiState(textEngine = TextEngine.OPENROUTER, offlineOnly = true)) {
      picks += it
    }
    rule.onNodeWithTag("translate_engine_mlkit").assertIsSelected()
    rule.onNodeWithTag("translate_engine_openrouter").assertIsNotEnabled().assertIsNotSelected()
  }

  @Test
  fun engineSelector_keeps48dpTouchTarget() {
    showEngine(TranslateUiState()) {}
    listOf("translate_engine_openrouter", "translate_engine_mlkit").forEach {
      rule.onNodeWithTag(it).assertTouchHeightIsEqualTo(48.dp)
    }
  }

  @Test
  fun languageLabelsAreBold() {
    show(TranslateUiState())
    listOf("English", "Tiếng Việt").forEach {
      assertEquals(
        FontWeight.Bold,
        layoutStyle(rule.onNodeWithText(it, useUnmergedTree = true)).fontWeight,
      )
    }
  }

  @Test
  fun swapIsAPrimary18spGlyphWith48dpTarget() {
    var swaps = 0
    show(TranslateUiState(), onSwap = { swaps++ })
    val glyph = layoutStyle(rule.onNodeWithText("⇄", useUnmergedTree = true))
    assertEquals(18.sp, glyph.fontSize)
    assertEquals(Color(0xFF1D5BD6), glyph.color)
    rule
      .onNodeWithTag("translate_swap")
      .assertTouchHeightIsEqualTo(48.dp)
      .assertHasClickAction()
      .performClick()
    assertEquals(1, swaps)
  }
}
