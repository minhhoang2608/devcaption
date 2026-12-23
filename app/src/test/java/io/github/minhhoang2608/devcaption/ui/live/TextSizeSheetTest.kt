package io.github.minhhoang2608.devcaption.ui.live

import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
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
import org.robolectric.shadows.ShadowDialog

/** The "Cỡ chữ phụ đề" sheet over the running session (mockup LiveTextSize). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TextSizeSheetTest {
  @get:Rule val rule = createComposeRule()

  private val sizes = mutableListOf<Int>()
  private var state by
    mutableStateOf(
      LiveUiState(
        ListenState.Listening,
        captions = listOf(Caption(1, 0, "Hello.", "Xin chào.", CaptionSource.Online, false)),
      )
    )

  private fun open() {
    rule.setContent {
      DevCaptionTheme {
        LiveScreen(
          state,
          onStartStop = {},
          onOpenSettings = {},
          onOpenSystemSettings = {},
          // The way the ViewModel gets the value back from the settings.
          onCaptionSize = {
            sizes += it
            val settings = AppSettings(captionSizeViSp = it)
            state =
              state.copy(
                captionSizeViSp = settings.captionSizeViSp,
                captionSizeEnSp = settings.captionSizeEnSp,
              )
          },
        )
      }
    }
    rule.onNodeWithTag("live_text_size").performClick()
    rule.onNodeWithTag("live_text_size_sheet").assertIsDisplayed()
  }

  private fun setSize(sp: Float) {
    rule.onNodeWithTag("live_text_size_slider").performSemanticsAction(
      SemanticsActions.SetProgress
    ) {
      it(sp)
    }
    rule.waitForIdle()
  }

  private fun textLayouts(): Map<String, TextLayoutResult> =
    rule
      .onAllNodes(
        SemanticsMatcher("has a text layout") {
          it.config.getOrNull(SemanticsActions.GetTextLayoutResult) != null
        },
        useUnmergedTree = true,
      )
      .fetchSemanticsNodes()
      .associate { node ->
        val out = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
        node.config[SemanticsProperties.Text].joinToString() to out.single()
      }

  private fun fontSize(text: String) = textLayouts().getValue(text).layoutInput.style.fontSize

  @Test
  fun slider_changesTheCaptionsBehindTheSheetAtOnce() {
    open()
    // The newest sentence is 2sp larger than the setting.
    assertEquals(22.sp, fontSize("Xin chào."))
    assertEquals(14.sp, fontSize("Hello."))
    setSize(28f)
    assertEquals(listOf(28), sizes)
    assertEquals(30.sp, fontSize("Xin chào."))
    assertEquals(20.sp, fontSize("Hello."))
    assertEquals(28.sp, fontSize("Mình sẽ deploy bản fix lên staging chiều nay."))
    assertEquals(20.sp, fontSize("I'll deploy the fix to staging this afternoon."))
    rule.onNodeWithTag("live_text_size_value").assertTextEquals("Tiếng Việt 28 sp, tiếng Anh 20 sp")
    rule.onNodeWithTag("live_text_size_sheet").assertIsDisplayed()
  }

  @Test
  fun slider_goesFrom16To32_andTellsTalkBackItsNameAndValue() {
    open()
    rule
      .onNodeWithTag("live_text_size_slider")
      .assertContentDescriptionEquals("Cỡ chữ phụ đề")
      .assert(
        SemanticsMatcher.expectValue(
          SemanticsProperties.StateDescription,
          "Tiếng Việt: 20 sp · Tiếng Anh: 14 sp",
        )
      )
    setSize(5f)
    setSize(40f)
    assertEquals(listOf(16, 32), sizes)
  }

  @Test
  fun back_closesTheSheet() {
    open()
    rule.runOnUiThread {
      (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
    }
    rule.waitForIdle()
    rule.onNodeWithTag("live_text_size_sheet").assertDoesNotExist()
  }

  @Test
  fun endOfTheSession_closesTheSheet_andTheNextOneStartsWithoutIt() {
    open()
    state = state.copy(listen = ListenState.Idle)
    rule.waitForIdle()
    rule.onNodeWithTag("live_text_size_sheet").assertDoesNotExist()
    state = state.copy(listen = ListenState.Listening)
    rule.waitForIdle()
    rule.onNodeWithTag("live_control_bar").assertIsDisplayed()
    rule.onNodeWithTag("live_text_size_sheet").assertDoesNotExist()
  }

  // The content without its window, which would ignore an overridden LocalDensity.
  private fun showContent(dark: Boolean = false, fontScale: Float = 1f, viSp: Int = 24) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          Column(Modifier.width(320.dp)) {
            TextSizeContent(viSp, AppSettings(captionSizeViSp = viSp).captionSizeEnSp) {}
          }
        }
      }
    }

  @Test
  fun doubleFont_withTheLargestCaptions_cutsNoText_andTheSliderIsReachable() {
    showContent(fontScale = 2f, viSp = 32)
    val texts = textLayouts()
    assertTrue("${texts.keys}", texts.size >= 4)
    texts.forEach { (text, layout) ->
      val paragraph = layout.multiParagraph
      assertFalse("$text loses lines", paragraph.didExceedMaxLines)
      assertTrue("$text height", paragraph.height <= layout.size.height + 1f)
      assertTrue("$text longest word", paragraph.minIntrinsicWidth <= layout.size.width + 1f)
    }
    rule.onNodeWithTag("live_text_size_slider").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("live_text_size_value").performScrollTo().assertIsDisplayed()
  }

  @Test fun lightMode_usesTheTokens() = checkColours(dark = false)

  @Test fun darkMode_usesTheTokens() = checkColours(dark = true)

  /** ContrastTest proves that these token pairs reach 4.5:1. */
  private fun checkColours(dark: Boolean) {
    showContent(dark = dark)
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    val drawn = textLayouts().mapValues { (_, layout) -> layout.layoutInput.style.color }
    val expected =
      mapOf(
        "Cỡ chữ phụ đề" to scheme.onSurface,
        "Mình sẽ deploy bản fix lên staging chiều nay." to scheme.onSurface,
        "I'll deploy the fix to staging this afternoon." to scheme.onSurfaceVariant,
        "Tiếng Việt 24 sp, tiếng Anh 17 sp" to scheme.onSurfaceVariant,
      )
    assertEquals(expected, drawn.filterKeys { it in expected })
  }
}
