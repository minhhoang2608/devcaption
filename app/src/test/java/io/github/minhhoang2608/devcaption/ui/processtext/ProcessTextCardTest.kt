package io.github.minhhoang2608.devcaption.ui.processtext

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProcessTextCardTest {
  @get:Rule val rule = createComposeRule()

  private fun show(
    state: ProcessTextUiState,
    copied: Boolean = false,
    onCopy: () -> Unit = {},
    onOpen: () -> Unit = {},
  ) = rule.setContent { DevCaptionTheme { ProcessTextCard(state, copied, onCopy, onOpen) } }

  private val done =
    ProcessTextUiState(
      source = "Please review the PR.",
      result = TranslateResult("Vui lòng review PR.", TranslationSource.OPENROUTER),
    )

  @Test
  fun showsSourceResultLabelAndButtons() {
    show(done)
    rule.onNodeWithText("Please review the PR.").assertIsDisplayed()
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
  fun loadingShowsSpinnerAndNoCopy() {
    show(ProcessTextUiState(source = "hi", loading = true))
    rule.onNodeWithTag("processtext_loading").assertIsDisplayed()
    rule.onNodeWithTag("processtext_copy").assertDoesNotExist()
    rule.onNodeWithTag("processtext_open").assertIsDisplayed()
  }

  @Test
  fun errorShowsMessage() {
    show(ProcessTextUiState(source = "hi", error = TranslateErrorKind.NO_CREDIT))
    rule.onNodeWithTag("processtext_error").assertIsDisplayed()
  }

  @Test
  fun copiedConfirmation() {
    show(done, copied = true)
    rule.onNodeWithText("Đã sao chép").assertIsDisplayed()
  }

  @Test
  fun buttonsInvokeCallbacks() {
    var copy = 0
    var open = 0
    show(done, onCopy = { copy++ }, onOpen = { open++ })
    rule.onNodeWithTag("processtext_copy").performClick()
    rule.onNodeWithTag("processtext_open").performClick()
    assertEquals(1, copy)
    assertEquals(1, open)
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
  fun resultIs14spAndCodeUsesInlineCodeStyle() {
    val text = "[VI] Run `kubectl get pods` to list them."
    show(done.copy(result = TranslateResult(text, TranslationSource.OPENROUTER)))
    val layout = resultLayout()
    assertEquals(14.sp, layout.layoutInput.style.fontSize)
    val code = layout.layoutInput.text.spanStyles.single()
    assertEquals("`kubectl get pods`", text.substring(code.start, code.end))
    assertEquals(FontFamily.Monospace, code.item.fontFamily)
    assertEquals(12.sp, code.item.fontSize)
    assertEquals(Color(0xFFE9ECEA), code.item.background)
  }

  @Test
  fun actionsArePillsWith48dpTarget() {
    show(done)
    listOf("processtext_copy", "processtext_open").forEach {
      rule.onNodeWithTag(it).assertTouchHeightIsEqualTo(48.dp).assertHasClickAction()
    }
  }
}
