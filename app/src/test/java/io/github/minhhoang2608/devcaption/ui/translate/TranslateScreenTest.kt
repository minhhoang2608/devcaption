package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TranslateScreenTest {
  @get:Rule val rule = createComposeRule()

  private fun show(
    state: TranslateUiState,
    snackbar: SnackbarHostState = SnackbarHostState(),
    onErrorDismiss: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
  ) =
    rule.setContent {
      DevCaptionTheme {
        TranslateScreen(state, snackbar, {}, {}, {}, {}, onErrorDismiss, onOpenSettings)
      }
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
}
