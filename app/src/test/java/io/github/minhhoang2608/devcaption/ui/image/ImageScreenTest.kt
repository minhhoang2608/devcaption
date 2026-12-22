package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageScreenTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()
  private val state = mutableStateOf(ImageUiState())
  private val snackbar = SnackbarHostState()

  private val done =
    ImageUiState(
      step = ImageStep.Done,
      result =
        ImageTranslation(
          listOf(
            block("Your session has expired.", "Phiên đăng nhập đã hết hạn."),
            block("ERR_SESSION_401", "ERR_SESSION_401"),
          ),
          source = TranslationSource.OPENROUTER,
          direction = Direction.EN_VI,
        ),
      usage = UsageToday(3, 97),
    )

  private fun block(src: String, vi: String) =
    ImageBlock(listOf(RecognizedLine(1, src, TextBox(0, 0, 1, 1))), translation = vi)

  private fun show() =
    rule.setContent {
      DevCaptionTheme {
        ImageScreen(
          state = state.value,
          snackbarHostState = snackbar,
          onCancel = { calls += "cancel" },
          onSwap = { calls += "swap" },
          onViewChange = { calls += "view:$it" },
          onCopy = { calls += "copy" },
          onPickAnother = { calls += "pick" },
          onConsent = { calls += "consent:$it" },
        )
      }
    }

  @Test
  fun readingShowsStepAndCancel() {
    show()
    rule.onNodeWithText("Đang đọc chữ…").assertIsDisplayed()
    rule.onNodeWithText("Huỷ").assertIsDisplayed().performClick()
    assertEquals(listOf("cancel"), calls)
  }

  @Test
  fun layoutingShowsStep() {
    state.value = ImageUiState(step = ImageStep.Layouting)
    show()
    rule.onNodeWithText("Đang dựng bố cục…").assertIsDisplayed()
    rule.onNodeWithTag("image_cancel").assertIsDisplayed()
  }

  @Test
  fun translatingShowsStep() {
    state.value = ImageUiState(step = ImageStep.Translating)
    show()
    rule.onNodeWithText("Đang dịch…").assertIsDisplayed()
    rule.onNodeWithTag("image_cancel").assertIsDisplayed()
  }

  @Test
  fun doneShowsResult() {
    state.value = done
    show()
    rule.onNodeWithText("Phiên đăng nhập đã hết hạn.").assertIsDisplayed()
    rule.onNodeWithText("ERR_SESSION_401").assertIsDisplayed()
    rule.onNodeWithText("Bố cục đơn giản").assertIsDisplayed()
    rule.onNodeWithText("OpenRouter · free").assertIsDisplayed()
    rule.onNodeWithText("Theo bố cục").assertIsDisplayed()
    rule.onNodeWithText("Hôm nay: 3 lượt").assertIsDisplayed()
  }

  @Test
  fun copyAndPickAnotherInvokeCallbacks() {
    state.value = done
    show()
    rule.onNodeWithText("Sao chép").performClick()
    rule.onNodeWithText("Ảnh khác").performClick()
    assertEquals(listOf("copy", "pick"), calls)
  }

  @Test
  fun noTextShowsMessageAndPick() {
    state.value = ImageUiState(step = ImageStep.NoText)
    show()
    rule.onNodeWithText("Không tìm thấy chữ trong ảnh.").assertIsDisplayed()
    rule.onNodeWithText("Chọn ảnh khác").performClick()
    assertEquals(listOf("pick"), calls)
  }

  @Test
  fun openFailedShowsMessage() {
    state.value = ImageUiState(step = ImageStep.OpenFailed)
    show()
    rule.onNodeWithText("Không mở được ảnh này.").assertIsDisplayed()
    rule.onNodeWithTag("image_pick_other").assertIsDisplayed()
  }

  @Test
  fun aiLayoutHidesSimpleLabel() {
    state.value = done.copy(result = done.result!!.copy(layoutKind = LayoutKind.AI))
    show()
    rule.onAllNodesWithTag("image_layout_label").assertCountEquals(0)
  }

  @Test
  fun simpleLayoutShowsLabel() {
    state.value = done
    show()
    rule.onNodeWithText("Bố cục đơn giản").assertIsDisplayed()
  }

  @Test
  fun consentDialog_showsTextAndEqualButtons() {
    state.value = ImageUiState(showConsentDialog = true)
    show()
    rule
      .onNodeWithText("Gửi ảnh cho AI để dựng đúng bố cục? Model miễn phí có thể lưu lại ảnh.")
      .assertIsDisplayed()
    val allow = rule.onNodeWithTag("image_consent_allow").assertIsDisplayed()
    val deny = rule.onNodeWithTag("image_consent_deny").assertIsDisplayed()
    rule.onNodeWithText("Cho phép").assertIsDisplayed()
    rule.onNodeWithText("Chỉ đọc trên máy").assertIsDisplayed()
    val a = allow.fetchSemanticsNode().size
    val d = deny.fetchSemanticsNode().size
    assertEquals(a, d)
    allow.performClick()
    assertEquals(listOf("consent:true"), calls)
  }

  @Test
  fun consentDialog_denyCallsBack() {
    state.value = ImageUiState(showConsentDialog = true)
    show()
    rule.onNodeWithTag("image_consent_deny").performClick()
    assertEquals(listOf("consent:false"), calls)
  }

  @Test
  fun toggleButtonsSwitchViewAndKeepUsageBar() {
    state.value = done
    show()
    rule.onNodeWithTag("image_view_layout").assertIsSelected()
    rule.onNodeWithTag("image_view_overlay").assertIsNotSelected().performClick()
    assertEquals(listOf("view:Overlay"), calls)
    state.value = done.copy(view = ImageView.Overlay)
    rule.onNodeWithTag("image_view_overlay").assertIsSelected()
    rule.onNodeWithTag("image_overlay_progress").assertIsDisplayed()
    rule.onNodeWithText("Hôm nay: 3 lượt").assertIsDisplayed()
  }
}
