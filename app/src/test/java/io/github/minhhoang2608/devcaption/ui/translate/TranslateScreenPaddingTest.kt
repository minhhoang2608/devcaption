package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TranslateScreenPaddingTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun content_hasDesignHorizontalPadding_14dp() {
    rule.setContent {
      DevCaptionTheme {
        TranslateScreen(TranslateUiState(), SnackbarHostState(), {}, {}, {}, {}, {}, {}, {})
      }
    }
    val screen = rule.onNodeWithTag("screen_translate").getUnclippedBoundsInRoot()
    val input = rule.onNodeWithTag("translate_input").getUnclippedBoundsInRoot()
    assertEquals(14.dp, input.left - screen.left)
    assertEquals(14.dp, screen.right - input.right)
  }
}
