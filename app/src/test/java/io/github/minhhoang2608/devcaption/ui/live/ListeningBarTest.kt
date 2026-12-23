package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LocalMotion
import io.github.minhhoang2608.devcaption.ui.theme.Motion
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ListeningBarTest {
  @get:Rule val rule = createComposeRule()

  private var opened = 0

  /** The density is 1, so pixels are dp. The screen is 320dp wide. */
  private fun show(
    seconds: Int = 42 * 60 + 10,
    dark: Boolean = false,
    fontScale: Float = 1f,
    motion: Motion = Motion(),
    paused: Boolean = false,
  ) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          CompositionLocalProvider(LocalMotion provides motion) {
            ListeningBar(seconds, { opened++ }, paused = paused)
          }
        }
      }
    }

  private fun textLayouts(): List<TextLayoutResult> =
    rule
      .onAllNodes(
        SemanticsMatcher("has a text layout") {
          it.config.getOrNull(SemanticsActions.GetTextLayoutResult) != null
        },
        useUnmergedTree = true,
      )
      .fetchSemanticsNodes()
      .map { node ->
        val out = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
        out.single()
      }

  @Test
  fun bar_isOneButton_readAsNameAndTime() {
    show()
    rule
      .onNodeWithTag("listening_bar")
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
      .assertHasClickAction()
      .assertTextEquals("Đang nghe", "42:10")
      .assertHeightIsEqualTo(52.dp)
      .performClick()
    assertEquals(1, opened)
  }

  @Test fun lightMode_usesTheTokens() = checkColours(dark = false)

  @Test fun darkMode_usesTheTokens() = checkColours(dark = true)

  /** ContrastTest proves surface on ink, the same colours as this pair, to be at least 4.5:1. */
  private fun checkColours(dark: Boolean) {
    show(dark = dark)
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    assertEquals(scheme.surface, scheme.inverseOnSurface)
    assertEquals(scheme.onSurface, scheme.inverseSurface)
    assertEquals(List(2) { scheme.surface }, textLayouts().map { it.layoutInput.style.color })
  }

  @Test
  fun doubleFont_cutsNoText_onANarrowScreen() {
    show(seconds = 3725, fontScale = 2f)
    val texts = textLayouts()
    assertEquals(2, texts.size)
    texts.forEach { layout ->
      val name = layout.layoutInput.text.text
      val paragraph = layout.multiParagraph
      assertFalse("$name loses lines", paragraph.didExceedMaxLines)
      assertTrue("$name height", paragraph.height <= layout.size.height + 1f)
      assertTrue("$name longest word", paragraph.minIntrinsicWidth <= layout.size.width + 1f)
    }
    rule.onNodeWithTag("listening_bar").assertHeightIsAtLeast(52.dp).performClick()
    assertEquals(1, opened)
  }

  private fun topAfterThreeFrames(motion: Motion): Float {
    rule.mainClock.autoAdvance = false
    show(motion = motion)
    repeat(3) { rule.mainClock.advanceTimeByFrame() }
    return top()
  }

  private fun top() = rule.onNodeWithTag("listening_bar").fetchSemanticsNode().positionInRoot.y

  @Test
  fun bar_risesIntoPlace_withAnimationsOn() {
    assertTrue(topAfterThreeFrames(Motion(enabled = true)) > 1f)
    rule.mainClock.advanceTimeBy(400)
    assertEquals(0f, top(), 0.1f)
  }

  @Test
  fun bar_isInPlaceAtOnce_withAnimationsOff() {
    assertEquals(0f, topAfterThreeFrames(Motion(enabled = false)), 0.1f)
  }

  @Test
  fun paused_saysDaTamDungAndKeepsTimerAndClick() {
    show(paused = true)
    rule.onNodeWithText("Đã tạm dừng").assertExists()
    rule.onNodeWithText("Đang nghe").assertDoesNotExist()
    rule.onNodeWithTag("listening_bar_timer", useUnmergedTree = true).assertTextEquals("42:10")
    rule.onNodeWithTag("listening_bar").performClick()
    assertEquals(1, opened)
  }
}
