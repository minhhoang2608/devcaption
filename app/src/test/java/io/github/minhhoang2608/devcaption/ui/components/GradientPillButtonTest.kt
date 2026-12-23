package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.ui.theme.BodyFontFamily
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GradientPillButtonTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun clicksOnlyWhileEnabled() {
    var enabled by mutableStateOf(true)
    var clicks = 0
    rule.setContent {
      DevCaptionTheme { GradientPillButton("Dịch", { clicks++ }, enabled = enabled) }
    }
    val button = rule.onNodeWithText("Dịch")
    button.assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
    enabled = false
    button.assertIsNotEnabled().performClick()
    assertEquals(1, clicks)
  }

  @Test
  fun labelUsesTheBoldBodyFont() {
    rule.setContent { DevCaptionTheme { GradientPillButton("Dịch", {}) } }
    val layouts = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithText("Dịch", useUnmergedTree = true)
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action!!
      .invoke(layouts)
    val style = layouts.first().layoutInput.style
    assertEquals(BodyFontFamily, style.fontFamily)
    assertEquals(FontWeight.Bold, style.fontWeight)
    assertEquals(15.sp, style.fontSize)
  }
}
