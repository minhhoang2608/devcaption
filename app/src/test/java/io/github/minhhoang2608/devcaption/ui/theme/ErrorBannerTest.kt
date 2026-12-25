package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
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

  private fun setTwoActions(widthDp: Int) {
    rule.setContent {
      DevCaptionTheme {
        Box(Modifier.width(widthDp.dp)) {
          ErrorBanner(
            "Bật thông báo để giữ phiên trực tiếp chạy ổn định",
            modifier = Modifier.testTag("banner"),
            textModifier = Modifier.testTag("banner_text"),
            action = BannerAction("Bật thông báo", "banner_action") {},
            secondaryAction = BannerAction("Không nhắc lại", "banner_secondary") {},
            onClose = {},
            closeDescription = "Đóng",
          )
        }
      }
    }
  }

  @Test
  fun twoActions_textAndCloseOnFirstLine_buttonsBelow() {
    setTwoActions(320)
    val text = rule.onNodeWithTag("banner_text").getUnclippedBoundsInRoot()
    val close = rule.onNodeWithTag("banner_close").getUnclippedBoundsInRoot()
    val a = rule.onNodeWithTag("banner_action").getUnclippedBoundsInRoot()
    val b = rule.onNodeWithTag("banner_secondary").getUnclippedBoundsInRoot()
    assertTrue(text.bottom <= a.top && text.bottom <= b.top)
    assertTrue(close.top < text.bottom)
    assertTrue(close.bottom <= a.top + 4.dp)
  }

  @Test
  fun twoActions_buttonsWrapWhenTooNarrow() {
    setTwoActions(120)
    val a = rule.onNodeWithTag("banner_action").getUnclippedBoundsInRoot()
    val b = rule.onNodeWithTag("banner_secondary").getUnclippedBoundsInRoot()
    assertTrue("a=$a b=$b", a.top >= b.bottom)
    rule.onNodeWithTag("banner_action").assertIsDisplayed()
    rule.onNodeWithTag("banner_secondary").assertIsDisplayed()
  }

  @Test
  fun twoActions_textIsNotSqueezed() {
    setTwoActions(320)
    val text = rule.onNodeWithTag("banner_text").getUnclippedBoundsInRoot()
    assertTrue(text.right - text.left >= 200.dp)
    val layouts = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithTag("banner_text")
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action
      ?.invoke(layouts)
    assertTrue(layouts.single().lineCount <= 3)
  }

  @Test
  fun oneAction_staysOnOneRow() {
    rule.setContent {
      DevCaptionTheme {
        Box(Modifier.width(360.dp)) {
          ErrorBanner(
            "Lỗi",
            textModifier = Modifier.testTag("banner_text"),
            action = BannerAction("Cài đặt", "banner_action") {},
          )
        }
      }
    }
    val text = rule.onNodeWithTag("banner_text").getUnclippedBoundsInRoot()
    val a = rule.onNodeWithTag("banner_action").getUnclippedBoundsInRoot()
    assertTrue(a.top < text.bottom)
  }
}
