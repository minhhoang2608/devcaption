package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TranslateScreenTest {
  @get:Rule val rule = createComposeRule()

  private fun show(state: TranslateUiState, snackbar: SnackbarHostState = SnackbarHostState()) =
    rule.setContent { DevCaptionTheme { TranslateScreen(state, snackbar, {}, {}, {}, {}) } }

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
}
