package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ErrorBannerTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun bannerUsesTheMockupInsets14spTextAndPillAction() {
    var clicked = false
    rule.setContent {
      DevCaptionTheme {
        ErrorBanner(
          "Lỗi",
          modifier = Modifier.testTag("banner"),
          textModifier = Modifier.testTag("banner_text"),
          action = BannerAction("Cài đặt", "banner_action") { clicked = true },
        )
      }
    }
    val banner = rule.onNodeWithTag("banner").getUnclippedBoundsInRoot()
    val text = rule.onNodeWithTag("banner_text").getUnclippedBoundsInRoot()
    val action = rule.onNodeWithTag("banner_action").getUnclippedBoundsInRoot()
    assertEquals(16.dp, text.left - banner.left)
    assertEquals(6.dp, banner.right - action.right)
    assertTrue(action.bottom - action.top >= 44.dp)
    assertEquals(16.dp, banner.left - rule.onRoot().getUnclippedBoundsInRoot().left)

    val layouts = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithTag("banner_text")
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action
      ?.invoke(layouts)
    assertEquals(14.sp, layouts.single().layoutInput.style.fontSize)

    rule.onNodeWithText("Cài đặt").performClick()
    assertTrue(clicked)
  }

  @Test
  fun bannerWithoutActionShowsTextOnly() {
    rule.setContent {
      DevCaptionTheme { ErrorBanner("Mất kết nối", modifier = Modifier.testTag("banner")) }
    }
    rule.onNodeWithText("Mất kết nối").assertExists()
    rule.onNodeWithTag("banner_action").assertDoesNotExist()
  }
}
