package io.github.minhhoang2608.devcaption.ui.processtext

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProcessTextCardTest {
  @get:Rule val rule = createComposeRule()

  private fun show(
    state: ProcessTextUiState,
    onCopy: () -> Unit = {},
    onOpen: () -> Unit = {},
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
    fontScale: Float = 1f,
  ) =
    rule.setContent {
      val density = LocalDensity.current.density
      CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
        DevCaptionTheme { ProcessTextCard(state, onCopy, onOpen, onClose, modifier) }
      }
    }

  private val done =
    ProcessTextUiState(
      source = "Please review the PR.",
      result = TranslateResult("Vui lòng review PR.", TranslationSource.OPENROUTER),
    )

  @Test
  fun showsSourceResultLabelAndButtons() {
    show(done)
    rule.onNodeWithText("DevCaption").assertIsDisplayed()
    // The selection is still visible in the other app.
    rule.onNodeWithText("Please review the PR.").assertDoesNotExist()
    rule.onNodeWithText("Vui lòng review PR.").assertIsDisplayed()
    rule.onNodeWithText(TranslationSource.OPENROUTER.label).assertIsDisplayed()
    rule.onNodeWithText("Sao chép").assertIsDisplayed()
    rule.onNodeWithText("Mở trong app").assertIsDisplayed()
  }

  @Test
  fun mlKitLabel() {
    show(done.copy(result = TranslateResult("x", TranslationSource.MLKIT)))
    rule.onNodeWithText("ML Kit · offline").assertIsDisplayed()
  }

  @Test
  fun showsCodeInResultUnchanged() {
    val text = "[VI] Run `kubectl get pods` to list them."
    show(
      done.copy(
        source = "Run `kubectl get pods` to list them.",
        result = TranslateResult(text, TranslationSource.OPENROUTER),
      )
    )
    rule.onNodeWithTag("processtext_result").assertTextEquals(text)
  }

  @Test
  fun loadingShowsBarsAndNoCopy() {
    show(ProcessTextUiState(source = "hi", loading = true))
    rule.onNodeWithTag("processtext_loading").assertIsDisplayed()
    rule.onNodeWithContentDescription("Đang dịch…").assertIsDisplayed()
    rule.onNodeWithTag("processtext_copy").assertDoesNotExist()
    rule.onNodeWithTag("processtext_open").assertIsDisplayed()
  }

  @Test
  fun errorShowsMessage() {
    show(ProcessTextUiState(source = "hi", error = TranslateErrorKind.NO_CREDIT))
    rule.onNodeWithTag("processtext_error").assertIsDisplayed()
  }

  @Test
  fun copyLabel_changesFor1600ms() {
    show(done)
    rule.waitForIdle()
    rule.mainClock.autoAdvance = false
    rule.onNodeWithTag("processtext_copy").performClick()
    // The clock is stopped, so the click's state change reaches the recomposer only when idle.
    rule.waitForIdle()
    rule.mainClock.advanceTimeBy(100)
    rule.onNodeWithText("Đã sao chép").assertExists()
    rule.mainClock.advanceTimeBy(1_400)
    rule.onNodeWithText("Đã sao chép").assertExists()
    rule.mainClock.advanceTimeBy(200)
    rule.waitForIdle()
    rule.mainClock.advanceTimeBy(100)
    rule.onNodeWithText("Đã sao chép").assertDoesNotExist()
    rule.onNodeWithText("Sao chép").assertExists()
  }

  @Test
  fun buttonsInvokeCallbacks() {
    var copy = 0
    var open = 0
    var close = 0
    show(done, onCopy = { copy++ }, onOpen = { open++ }, onClose = { close++ })
    rule.onNodeWithTag("processtext_copy").performClick()
    rule.onNodeWithTag("processtext_open").performClick()
    assertEquals(1, copy)
    assertEquals(1, open)
    assertEquals(0, close)
    rule.onNodeWithContentDescription("Đóng").performClick()
    assertEquals(1, close)
  }

  private fun resultLayout(): TextLayoutResult {
    val out = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithTag("processtext_result", useUnmergedTree = true)
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action!!
      .invoke(out)
    return out.first()
  }

  @Test
  fun resultIs17spAndCodeUsesInlineCodeStyle() {
    val text = "[VI] Run `kubectl get pods` to list them."
    show(done.copy(result = TranslateResult(text, TranslationSource.OPENROUTER)))
    val layout = resultLayout()
    assertEquals(17.sp, layout.layoutInput.style.fontSize)
    val code = layout.layoutInput.text.spanStyles.single()
    assertEquals("`kubectl get pods`", text.substring(code.start, code.end))
    assertEquals(FontFamily.Monospace, code.item.fontFamily)
    assertEquals(0.88.em, code.item.fontSize)
    assertEquals(Color(0xFFEEF3FB), code.item.background)
  }

  @Test
  fun actionsHave48dpTargets() {
    show(done)
    assertActionTargets()
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun longResultScrolls_andTheButtonsStay_withALargeFont() {
    val long = (1..60).joinToString(" ") { "Dòng $it của log." }
    show(
      done.copy(result = TranslateResult(long, TranslationSource.OPENROUTER)),
      modifier = Modifier.heightIn(max = 360.dp),
      fontScale = 2f,
    )
    val card = rule.onNodeWithTag("processtext_card").getUnclippedBoundsInRoot()
    assertTrue("card is ${card.bottom - card.top}", card.bottom - card.top <= 361.dp)
    listOf("processtext_copy", "processtext_open", "processtext_close").forEach {
      val bounds = rule.onNodeWithTag(it).assertIsDisplayed().getUnclippedBoundsInRoot()
      assertTrue("$it is outside", bounds.bottom <= card.bottom && bounds.right <= card.right)
    }
    assertActionTargets()
    rule.onNode(hasScrollAction()).assertIsDisplayed()
  }

  private fun assertActionTargets() {
    val min = with(rule.density) { 48.dp.toPx() } - 0.5f
    listOf("processtext_copy", "processtext_open", "processtext_close").forEach {
      val touch =
        rule.onNodeWithTag(it).assertHasClickAction().fetchSemanticsNode().touchBoundsInRoot
      assertTrue("$it is $touch", touch.height >= min && touch.width >= min)
    }
  }
}
