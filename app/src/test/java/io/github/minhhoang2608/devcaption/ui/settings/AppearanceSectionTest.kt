package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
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
class AppearanceSectionTest {
  @get:Rule val rule = createComposeRule()
  private var mode by mutableStateOf(AppSettingsDefault)

  private fun show(fontScale: Float = 1f) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = false) {
          Column(Modifier.width(320.dp)) { AppearanceSection(mode) { mode = it } }
        }
      }
    }

  private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
    val out = mutableListOf<TextLayoutResult>()
    fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
    return out.single()
  }

  @Test
  fun autoIsSelectedByDefault_andEachModeHasItsDescription() {
    show()
    rule.onNodeWithText("Giao diện").assertExists()
    rule.onNodeWithText("Chế độ màu").assertExists()
    rule.onNodeWithContentDescription("Chế độ màu").assertExists()
    rule.onNodeWithTag("pref_theme_auto").assertTextEquals("Tự động").assertIsSelected()
    rule
      .onNodeWithTag("pref_theme_description")
      .assertTextEquals("Theo chế độ sáng, tối của điện thoại")

    rule.onNodeWithTag("pref_theme_light").assertTextEquals("Sáng").performClick()
    assertEquals(ThemeMode.LIGHT, mode)
    rule.onNodeWithTag("pref_theme_light").assertIsSelected()
    rule.onNodeWithTag("pref_theme_auto").assertIsNotSelected()
    rule.onNodeWithTag("pref_theme_description").assertTextEquals("Luôn dùng nền sáng")

    rule.onNodeWithTag("pref_theme_dark").assertTextEquals("Tối").performClick()
    assertEquals(ThemeMode.DARK, mode)
    rule.onNodeWithTag("pref_theme_description").assertTextEquals("Luôn dùng nền tối")
  }

  @Test
  fun selectedPartUsesTheContainerTextColour() {
    show()
    val scheme = lightDevCaptionScheme()
    assertEquals(
      scheme.onPrimaryContainer,
      rule.onNodeWithTag("pref_theme_auto").layout().layoutInput.style.color,
    )
    assertEquals(
      scheme.onSurface,
      rule.onNodeWithTag("pref_theme_dark").layout().layoutInput.style.color,
    )
  }

  // Real font metrics, so the measured text is the one a phone would draw.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun partsAreTouchableAndNotCutAtDoubleFontSize() {
    show(fontScale = 2f)
    for (tag in listOf("pref_theme_light", "pref_theme_dark", "pref_theme_auto")) {
      val part = rule.onNodeWithTag(tag)
      part.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
      // Density is 1, so dp and px are the same here.
      val bounds = part.getUnclippedBoundsInRoot()
      val text = part.layout().multiParagraph
      assertTrue("$tag height", text.height <= bounds.height.value + 1f)
      assertTrue("$tag longest word", text.intrinsics.minIntrinsicWidth <= bounds.width.value)
    }
  }

  private companion object {
    val AppSettingsDefault = PrefsState().themeMode
  }
}
