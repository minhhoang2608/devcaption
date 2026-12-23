package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
// Tall screen, so the result card is above the fold.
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
    onClear: () -> Unit = {},
    onPaste: () -> Unit = {},
    onShare: () -> Unit = {},
    onOpenRecent: (Long) -> Unit = {},
    onCopy: () -> Unit = {},
  ) =
    rule.setContent {
      DevCaptionTheme(darkTheme = dark) {
        TranslateScreen(
          state,
          snackbar,
          {},
          {},
          onSwap,
          onCopy,
          onErrorDismiss,
          onOpenSettings,
          onKeep,
          onFavorite,
          onTakePhoto = onTakePhoto,
          onPickImage = onPickImage,
          onClear = onClear,
          onPaste = onPaste,
          onShare = onShare,
          onOpenRecent = onOpenRecent,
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
  fun usageBar_hasThe22dpInsetAndTheProgress() {
    show(TranslateUiState(input = "x", usage = UsageToday(3, 997)))
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    val bar = rule.onNodeWithTag("translate_usage").getUnclippedBoundsInRoot()
    assertEquals(22.dp, bar.left - root.left)
    assertEquals(22.dp, root.right - bar.right)
    val progress =
      rule
        .onNodeWithTag("translate_usage_progress", useUnmergedTree = true)
        .fetchSemanticsNode()
        .config[SemanticsProperties.ProgressBarRangeInfo]
    assertEquals(0.003f, progress.current, 0.0001f)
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
    assertEquals(6.dp, banner.right - action.right)
    assertTrue(action.bottom - action.top >= 48.dp)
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
    rule.onNodeWithTag("translate_error").assertIsDisplayed()
    rule.onNodeWithText("API key không hợp lệ, kiểm tra trong Cài đặt.").assertIsDisplayed()
  }

  @Test
  fun noModelAvailableWarning_showsExactText() {
    show(TranslateUiState(input = "x", result = "y", warning = TranslateWarning.NoModelAvailable))
    rule.onNodeWithTag("translate_error").assertIsDisplayed()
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
    show(TranslateUiState(result = "y", keepTerms = true), onKeep = { calls += it })
    rule.onNodeWithText("Giữ thuật ngữ tiếng Anh").assertIsDisplayed()
    rule.onNodeWithTag("translate_keep_terms").assertIsOn().performClick()
    assertEquals(listOf(false), calls)
  }

  @Test
  fun toggleOffState() {
    show(TranslateUiState(result = "y", keepTerms = false))
    rule.onNodeWithText("Giữ thuật ngữ tiếng Anh").assertIsDisplayed()
    rule.onNodeWithTag("translate_keep_terms").assertIsOff()
  }

  @Test
  fun resultCardShowsItsActionsAndFavoriteCallsBack() {
    var taps = 0
    show(TranslateUiState(input = "x", result = "kết quả", historyId = 3), onFavorite = { taps++ })
    rule.onNodeWithText("Sao chép").assertIsDisplayed()
    rule.onNodeWithContentDescription("Yêu thích").assertIsDisplayed()
    rule.onNodeWithContentDescription("Chia sẻ").assertIsDisplayed()
    rule.onNodeWithText("Giữ thuật ngữ tiếng Anh").assertIsDisplayed()
    rule.onNodeWithTag("translate_favorite").assertIsOff().assertIsEnabled().performClick()
    assertEquals(1, taps)
  }

  @Test
  fun favorite_showsOnState() {
    show(TranslateUiState(input = "x", result = "kết quả", historyId = 3, favorite = true))
    rule.onNodeWithTag("translate_favorite").assertIsOn()
  }

  @Test
  fun favorite_disabledWhenResultNotSaved() {
    show(TranslateUiState(input = "x", result = "kết quả"))
    rule.onNodeWithTag("translate_favorite").assertIsNotEnabled()
  }

  @Test
  fun everyActionKeepsA48dpTouchTarget() {
    show(TranslateUiState(input = "x", result = "kết quả", historyId = 3))
    listOf(
        "translate_swap",
        "translate_clear",
        "translate_paste",
        "translate_take_photo",
        "translate_pick_image",
        "translate_button",
        "translate_copy",
        "translate_favorite",
        "translate_share",
        "translate_keep_terms",
      )
      .forEach {
        val touch = rule.onNodeWithTag(it).fetchSemanticsNode().touchBoundsInRoot
        assertTrue("$it: $touch", touch.height >= with(rule.density) { 48.dp.toPx() } - 0.5f)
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
  fun inputAndResultUseTheMockupSizes() {
    show(TranslateUiState(input = "Deploy failed.", result = "Deploy bị lỗi."))
    assertEquals(16.sp, fontSizeOf("translate_input"))
    assertEquals(17.sp, fontSizeOf("translate_result"))
  }

  private val codeText = "Pipeline bị lỗi khi chạy `npm ci` trên runner staging."

  private fun assertCodeSpan(dark: Boolean, bg: Color) {
    show(TranslateUiState(result = codeText), dark = dark)
    val styles = resultText().spanStyles
    assertEquals(1, styles.size)
    val code = styles.single()
    assertEquals("`npm ci`", codeText.substring(code.start, code.end))
    assertEquals(FontFamily.Monospace, code.item.fontFamily)
    assertEquals(0.88.em, code.item.fontSize)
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

  private fun textOf(tag: String) =
    rule.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString {
      it.text
    }

  @Test
  fun direction_followsTheState_andSwapCallsBack() {
    var swaps = 0
    var state by mutableStateOf(TranslateUiState())
    rule.setContent {
      DevCaptionTheme {
        TranslateScreen(state, SnackbarHostState(), {}, {}, { swaps++ }, {}, {}, {}, {})
      }
    }
    assertEquals("English", textOf("translate_from"))
    assertEquals("Tiếng Việt", textOf("translate_to"))
    rule.onNodeWithContentDescription("Đổi chiều dịch").assertHasClickAction().performClick()
    assertEquals(1, swaps)
    state = state.copy(direction = Direction.VI_EN)
    rule.waitForIdle()
    assertEquals("Tiếng Việt", textOf("translate_from"))
    assertEquals("English", textOf("translate_to"))
  }

  @Test
  fun emptyInput_showsHint_noClear_noResult() {
    show(TranslateUiState())
    rule.onNodeWithText("Nhập hoặc dán nội dung cần dịch").assertIsDisplayed()
    rule.onNodeWithTag("translate_clear").assertDoesNotExist()
    rule.onNodeWithTag("translate_result_card").assertDoesNotExist()
    rule.onNodeWithTag("translate_keep_terms").assertDoesNotExist()
    rule.onNodeWithTag("translate_recent").assertDoesNotExist()
  }

  @Test
  fun typedInput_showsClear_andIconsCallBack() {
    val calls = mutableListOf<String>()
    show(
      TranslateUiState(input = "x"),
      onClear = { calls += "clear" },
      onPaste = { calls += "paste" },
      onTakePhoto = { calls += "photo" },
      onPickImage = { calls += "pick" },
    )
    rule.onNodeWithText("Nhập hoặc dán nội dung cần dịch").assertDoesNotExist()
    listOf("Xoá nội dung", "Dán", "Chụp ảnh", "Chọn ảnh").forEach {
      rule.onNodeWithContentDescription(it).assertIsDisplayed().performClick()
    }
    assertEquals(listOf("clear", "paste", "photo", "pick"), calls)
  }

  private val recent =
    listOf(3L, 2L).map {
      HistoryItem(it, "src$it", "res$it", Direction.EN_VI, "OpenRouter · free", false, it)
    }

  @Test
  fun recent_isListedWhileInputIsEmpty_andOpens() {
    val opened = mutableListOf<Long>()
    show(TranslateUiState(recent = recent), onOpenRecent = { opened += it })
    rule.onNodeWithText("Dịch gần đây").assertIsDisplayed()
    rule.onNodeWithText("res3").assertIsDisplayed()
    rule.onNodeWithTag("translate_recent_2").assertIsDisplayed().performClick()
    assertEquals(listOf(2L), opened)
  }

  @Test
  fun recent_isHiddenOnceThereIsInput() {
    show(TranslateUiState(input = "x", recent = recent))
    rule.onNodeWithText("Dịch gần đây").assertDoesNotExist()
  }

  @Test
  fun loading_showsThreeBarsInPlaceOfTheResult() {
    var state by mutableStateOf(TranslateUiState(input = "x", result = "cũ", loading = true))
    rule.setContent {
      DevCaptionTheme { TranslateScreen(state, SnackbarHostState(), {}, {}, {}, {}, {}, {}, {}) }
    }
    rule.onNodeWithTag("translate_loading").assertIsDisplayed()
    rule.onAllNodesWithTag("translate_loading_bar", useUnmergedTree = true).assertCountEquals(3)
    rule.onNodeWithTag("translate_result").assertDoesNotExist()
    rule.onNodeWithTag("translate_button").assertIsNotEnabled()
    state = state.copy(result = "mới", loading = false)
    rule.waitForIdle()
    rule.onNodeWithTag("translate_loading").assertDoesNotExist()
    rule.onNodeWithText("mới").assertIsDisplayed()
  }

  private fun sweepPosition(motion: Motion = Motion()): State<Float> {
    lateinit var position: State<Float>
    rule.mainClock.autoAdvance = false
    rule.setContent {
      CompositionLocalProvider(LocalMotion provides motion) {
        position = rememberLoadingSweepPosition()
      }
    }
    rule.mainClock.advanceTimeBy(96)
    return position
  }

  @Test
  fun loadingLight_crossesInOnePointOneSeconds_andRepeats() {
    val position = sweepPosition()
    val start = position.value
    assertTrue("start: $start", start in -1f..-0.7f)
    rule.mainClock.advanceTimeBy(304)
    assertEquals(start + 2f * 304 / 1100, position.value, 0.05f)
    rule.mainClock.advanceTimeBy(796)
    assertEquals(start, position.value, 0.05f)
  }

  @Test
  fun loadingLight_isStillAndOutsideTheBarsWhenAnimationsAreOff() {
    val position = sweepPosition(Motion(enabled = false))
    assertEquals(-1f, position.value, 0f)
    rule.mainClock.advanceTimeBy(304)
    assertEquals(-1f, position.value, 0f)
  }

  @Test
  fun resultCard_risesWhenNew_butNotWhenItComesBackAfterAnError() {
    val loading = TranslateUiState(input = "x", result = "cũ", loading = true)
    var state by mutableStateOf(loading)
    rule.setContent {
      DevCaptionTheme { TranslateScreen(state, SnackbarHostState(), {}, {}, {}, {}, {}, {}, {}) }
    }
    rule.waitForIdle()
    rule.mainClock.autoAdvance = false
    fun top() = rule.onNodeWithTag("translate_result").fetchSemanticsNode().positionInRoot.y
    // How far the card still has to rise shortly after it appears.
    fun riseLeftAfter(next: TranslateUiState): Float {
      state = next
      rule.waitForIdle()
      rule.mainClock.advanceTimeBy(48)
      val early = top()
      rule.mainClock.advanceTimeBy(400)
      return early - top()
    }

    val first = riseLeftAfter(loading.copy(result = "mới", loading = false))
    assertTrue("rise left: $first", first > 1f)

    state = loading.copy(result = "mới")
    rule.waitForIdle()
    rule.mainClock.advanceTimeBy(48)
    rule.onNodeWithTag("translate_result").assertDoesNotExist()
    val failed =
      riseLeftAfter(
        loading.copy(result = "mới", loading = false, error = TranslateErrorKind.NETWORK)
      )
    assertEquals(0f, failed, 0.01f)
  }

  @Test
  fun copyLabel_changesFor1600ms() {
    var copies = 0
    show(TranslateUiState(input = "x", result = "kết quả"), onCopy = { copies++ })
    rule.waitForIdle()
    rule.mainClock.autoAdvance = false
    rule.onNodeWithTag("translate_copy").performClick()
    // The clock is stopped, so the click's state change reaches the recomposer only when idle.
    rule.waitForIdle()
    rule.mainClock.advanceTimeBy(100)
    rule.onNodeWithText("Đã sao chép").assertExists()
    assertEquals(1, copies)
    rule.mainClock.advanceTimeBy(1_400)
    rule.onNodeWithText("Đã sao chép").assertExists()
    rule.mainClock.advanceTimeBy(200)
    rule.waitForIdle()
    rule.mainClock.advanceTimeBy(100)
    rule.onNodeWithText("Đã sao chép").assertDoesNotExist()
    rule.onNodeWithText("Sao chép").assertExists()
  }

  @Test
  fun share_callsBack() {
    var shares = 0
    show(TranslateUiState(input = "x", result = "kết quả"), onShare = { shares++ })
    rule.onNodeWithTag("translate_share").performClick()
    assertEquals(1, shares)
  }

  @Test
  fun limitReached_showsTheBarAboveTheOfflineResult() {
    show(
      TranslateUiState(
        input = "x",
        result = "y",
        source = TranslationSource.MLKIT,
        limitReached = true,
      )
    )
    rule.onNodeWithText("Đã hết lượt dịch hôm nay, chuyển sang dịch offline.").assertIsDisplayed()
    rule.onNodeWithTag("translate_result").assertIsDisplayed()
    val bar = rule.onNodeWithTag("translate_error").getUnclippedBoundsInRoot()
    val content = rule.onNodeWithTag("translate_scroll").getUnclippedBoundsInRoot()
    assertTrue(bar.bottom <= content.top)
  }

  // Real font metrics, so the texts are as wide as on a phone.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun doubleFontSize_keepsEveryActionInsideTheCard() {
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme {
          Box(Modifier.width(320.dp)) {
            TranslateScreen(
              TranslateUiState(input = "x", result = "kết quả", historyId = 3),
              SnackbarHostState(),
              {},
              {},
              {},
              {},
              {},
              {},
              {},
            )
          }
        }
      }
    }
    val card = rule.onNodeWithTag("translate_input_card").getUnclippedBoundsInRoot()
    listOf(
        "translate_clear",
        "translate_swap",
        "translate_pick_image",
        "translate_button",
        "translate_copy",
        "translate_favorite",
        "translate_share",
      )
      .forEach {
        val node = rule.onNodeWithTag(it)
        node.performScrollTo().assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("$it is cut", bounds.right <= card.right && bounds.left >= card.left)
        assertTrue("$it is too small", bounds.right - bounds.left >= 48.dp)
      }
  }
}
