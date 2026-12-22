package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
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
          onCopy = { calls += "copy" },
          onPickAnother = { calls += "pick" },
          onLeave = { calls += "leave" },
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
  fun leavingCallsOnLeave() {
    val shown = mutableStateOf(true)
    rule.setContent {
      DevCaptionTheme {
        if (shown.value)
          ImageScreen(
            state = state.value,
            snackbarHostState = snackbar,
            onCancel = {},
            onSwap = {},
            onCopy = {},
            onPickAnother = {},
            onLeave = { calls += "leave" },
          )
      }
    }
    shown.value = false
    rule.waitForIdle()
    assertEquals(listOf("leave"), calls)
  }
}
