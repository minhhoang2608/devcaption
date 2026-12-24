package io.github.minhhoang2608.devcaption.ui.live

import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
// Legacy graphics can't tell whether a tap is inside the rounded sheet.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SavedSessionSheetTest {
  @get:Rule val rule = createComposeRule()

  private val session =
    SessionSummary(7, "Sprint review API", 0, 42 * 60 + 10, 212, 9, speakerCount = 3)
  private val renames = mutableListOf<Pair<Long, String>>()
  private val continued = mutableListOf<Long>()
  private val opened = mutableListOf<Long>()
  private var closed = 0
  private var state by mutableStateOf(LiveUiState(savedSession = session))

  /** Closes the sheet the way the ViewModel does. */
  private fun close() {
    state = state.copy(savedSession = null)
  }

  private var keyboardHides = 0
  private val fakeKeyboard =
    object : SoftwareKeyboardController {
      override fun show() {}

      override fun hide() {
        keyboardHides++
      }
    }

  private fun showScreen(owner: LifecycleOwner? = null) {
    rule.setContent {
      CompositionLocalProvider(
        LocalLifecycleOwner provides (owner ?: LocalLifecycleOwner.current)
      ) {
        DevCaptionTheme(darkTheme = false) {
          LiveScreen(
            state,
            onStartStop = {},
            onOpenSettings = {},
            onOpenSystemSettings = {},
            onContinue = {
              continued += it
              close()
            },
            onRenameSession = { id, title -> renames += id to title },
            onSavedSessionClosed = {
              closed++
              close()
            },
            onOpenSession = {
              opened += it
              close()
            },
          )
        }
      }
    }
    rule.waitForIdle()
  }

  private fun showContent(dark: Boolean = false, fontScale: Float = 1f) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          Column(Modifier.width(320.dp)) {
            SavedSessionContent(session, "", {}, {}, { continued += 7L }, { opened += 7L })
          }
        }
      }
    }

  private fun assertClosed() {
    rule.waitForIdle()
    rule.onNodeWithTag("live_saved_sheet").assertDoesNotExist()
  }

  @Test
  fun sheet_showsDurationSpeakersAndName() {
    showScreen()
    rule
      .onNodeWithText("Đã lưu phiên")
      .assertIsDisplayed()
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule
      .onNodeWithTag("live_saved_info")
      .assertIsDisplayed()
      .assertTextEquals("Sprint review API · 42 phút · 3 người nói")
    rule
      .onNodeWithTag("live_saved_name")
      .assertIsDisplayed()
      .assertTextContains("Tên phiên")
      .assertTextContains("Sprint review API")
    rule.onNodeWithTag("live_saved_continue").assertIsDisplayed().assertTextEquals("Nghe tiếp")
    rule.onNodeWithTag("live_saved_open").assertIsDisplayed().assertTextEquals("Xem lại")
  }

  @Test
  fun sheet_showsSecondsUnderAMinute() {
    state = state.copy(savedSession = session.copy(durationSec = 45))
    showScreen()
    rule
      .onNodeWithTag("live_saved_info")
      .assertTextEquals("Sprint review API · 45 giây · 3 người nói")
    rule.onAllNodesWithText("0 phút", substring = true).assertCountEquals(0)
  }

  @Test
  fun noSheet_whileListening_afterASpeechError_orWithoutASession() {
    state = LiveUiState(listen = ListenState.Listening, savedSession = session)
    showScreen()
    assertClosed()
    val error = SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit)
    state = LiveUiState(speechError = error, savedSession = session)
    assertClosed()
    rule.onNodeWithTag("live_speech_error").assertIsDisplayed()
    state = LiveUiState()
    assertClosed()
  }

  @Test
  fun back_closesTheSheet_andSavesTheTypedName() {
    showScreen()
    rule.onNodeWithTag("live_saved_name").performTextInput("Họp API")
    rule.waitForIdle()
    assertTrue(renames.isEmpty())
    rule.runOnUiThread {
      (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
    }
    assertClosed()
    assertEquals(1, closed)
    assertEquals(listOf(7L to "Họp API"), renames)
  }

  @Test
  fun closingWithoutAName_renamesNothing() {
    showScreen()
    rule.onNodeWithTag("live_saved_name").performTextInput("  ")
    rule.runOnUiThread { close() }
    assertClosed()
    assertTrue(renames.isEmpty())
  }

  @Test
  fun doneKey_savesTheName_andKeepsTheSheet() {
    showScreen()
    rule.onNodeWithTag("live_saved_name").performTextInput("Họp API")
    rule.onNodeWithTag("live_saved_name").performImeAction()
    rule.waitForIdle()
    assertEquals(listOf(7L to "Họp API"), renames)
    rule.onNodeWithTag("live_saved_sheet").assertIsDisplayed()
  }

  @Test
  fun doneKey_keepsTheSheetComposed_andShowsTheNewName_thenScrimDismissCallsOnDismissOnce() {
    showScreen()
    rule.onNodeWithTag("live_saved_name").performTextInput("Họp API")
    rule.onNodeWithTag("live_saved_name").performImeAction()
    rule.waitForIdle()
    // The ViewModel stores the rename and the sheet reads the new title.
    rule.runOnUiThread { state = state.copy(savedSession = session.copy(title = "Họp API")) }
    rule.mainClock.advanceTimeBy(500)
    rule.waitForIdle()
    rule.onNodeWithTag("live_saved_sheet").assertIsDisplayed()
    rule.onNodeWithTag("live_saved_info").assertTextEquals("Họp API · 42 phút · 3 người nói")
    assertEquals(0, closed)
    rule.runOnUiThread {
      (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
    }
    assertClosed()
    assertEquals(1, closed)
  }

  @Test
  fun doneKey_hidesTheKeyboard() {
    var done = 0
    rule.setContent {
      // The sheet window provides its own controller, so the content is tested without it.
      CompositionLocalProvider(LocalSoftwareKeyboardController provides fakeKeyboard) {
        DevCaptionTheme(darkTheme = false) {
          SavedSessionContent(session, "", {}, { done++ }, {}, {})
        }
      }
    }
    rule.onNodeWithTag("live_saved_name").performImeAction()
    rule.waitForIdle()
    assertEquals(1, done)
    assertEquals(1, keyboardHides)
  }

  @Test
  fun doneKey_hidesTheKeyboardOfTheSheetWindow() {
    val hiddenFor = mutableListOf<android.view.View>()
    rule.setContent {
      CompositionLocalProvider(LocalOwnWindowKeyboardHider provides { hiddenFor += it }) {
        DevCaptionTheme(darkTheme = false) {
          LiveScreen(
            state,
            onStartStop = {},
            onOpenSettings = {},
            onOpenSystemSettings = {},
            onContinue = {},
            onRenameSession = { id, title -> renames += id to title },
            onSavedSessionClosed = {},
            onOpenSession = {},
          )
        }
      }
    }
    rule.waitForIdle()
    rule.onNodeWithTag("live_saved_name").performTextInput("Demo sheet")
    rule.onNodeWithTag("live_saved_name").performImeAction()
    rule.waitForIdle()
    assertEquals(listOf(7L to "Demo sheet"), renames)
    assertTrue(hiddenFor.isNotEmpty())
    // The view handed over is the sheet's own dialog content, not the activity's.
    assertTrue(hiddenFor.single().parent is androidx.compose.ui.window.DialogWindowProvider)
  }

  @Test
  fun doneKey_movesFocusOffTheField_andTapFocusesItAgain() {
    rule.setContent {
      DevCaptionTheme(darkTheme = false) { SavedSessionContent(session, "", {}, {}, {}, {}) }
    }
    rule.onNodeWithTag("live_saved_name").performClick()
    rule.onNodeWithTag("live_saved_name").assertIsFocused()
    rule.onNodeWithTag("live_saved_name").performImeAction()
    rule.waitForIdle()
    rule.onNodeWithTag("live_saved_name").assertIsNotFocused()
    rule.onNodeWithTag("live_saved_name").performClick()
    rule.onNodeWithTag("live_saved_name").assertIsFocused()
  }

  @Test
  fun smallViewport_buttonsReachableByScroll() {
    rule.setContent {
      DevCaptionTheme(darkTheme = false) {
        Column(Modifier.height(200.dp)) { SavedSessionContent(session, "", {}, {}, {}, {}) }
      }
    }
    rule.onNodeWithTag("live_saved_open").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun leavingTheApp_savesTheTypedName() {
    val owner =
      object : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle
          get() = registry
      }
    owner.registry.currentState = Lifecycle.State.RESUMED
    showScreen(owner)
    rule.onNodeWithTag("live_saved_name").performTextInput("Họp API")
    rule.waitForIdle()
    rule.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
    rule.waitForIdle()
    assertEquals(listOf(7L to "Họp API"), renames)
  }

  @Test
  fun continueButton_continuesThisSession_andSavesTheName() {
    showScreen()
    rule.onNodeWithTag("live_saved_name").performTextInput("Họp API")
    rule.onNodeWithTag("live_saved_continue").performClick()
    assertClosed()
    assertEquals(listOf(7L), continued)
    assertEquals(listOf(7L to "Họp API"), renames)
    assertTrue(opened.isEmpty())
  }

  @Test
  fun openButton_opensThisSession_andSavesTheName() {
    showScreen()
    rule.onNodeWithTag("live_saved_name").performTextInput("Họp API")
    rule.onNodeWithTag("live_saved_open").performClick()
    assertClosed()
    assertEquals(listOf(7L), opened)
    assertEquals(listOf(7L to "Họp API"), renames)
    assertTrue(continued.isEmpty())
  }

  @Test
  fun touchTargets_areAtLeast48dp_andButtonsHaveTheirRole() {
    showContent()
    listOf("live_saved_name", "live_saved_continue", "live_saved_open").forEach {
      rule.onNodeWithTag(it).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }
    listOf("live_saved_continue", "live_saved_open").forEach {
      rule
        .onNodeWithTag(it)
        .assertHasClickAction()
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }
    // Side by side, as in the mockup.
    assertEquals(top("live_saved_continue"), top("live_saved_open"), 0.5f)
  }

  private fun top(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot().top.value

  private fun textLayouts(): Map<String, TextLayoutResult> =
    rule
      .onAllNodes(
        SemanticsMatcher("has a text layout") {
          it.config.getOrNull(SemanticsActions.GetTextLayoutResult) != null &&
            it.config.getOrNull(SemanticsProperties.Text) != null
        },
        useUnmergedTree = true,
      )
      .fetchSemanticsNodes()
      .associate { node ->
        val out = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
        node.config[SemanticsProperties.Text].joinToString() to out.single()
      }

  @Test
  fun doubleFont_cutsNoText_andStacksTheButtons() {
    showContent(fontScale = 2f)
    val texts = textLayouts()
    assertEquals(6, texts.size)
    texts.forEach { (text, layout) ->
      val paragraph = layout.multiParagraph
      assertFalse("$text loses lines", paragraph.didExceedMaxLines)
      assertTrue("$text height", paragraph.height <= layout.size.height + 1f)
      assertTrue("$text longest word", paragraph.minIntrinsicWidth <= layout.size.width + 1f)
    }
    assertTrue(top("live_saved_open") >= top("live_saved_continue") + 48f)
    rule.onNodeWithTag("live_saved_open").performScrollTo().assertIsDisplayed().performClick()
    assertEquals(listOf(7L), opened)
    rule.onNodeWithTag("live_saved_name").performScrollTo().assertIsDisplayed()
  }

  @Test fun lightMode_usesTheTokens() = checkColours(dark = false)

  @Test fun darkMode_usesTheTokens() = checkColours(dark = true)

  /** ContrastTest proves that these token pairs reach 4.5:1. */
  private fun checkColours(dark: Boolean) {
    showContent(dark = dark)
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    val colors = if (dark) darkDevCaptionColors() else lightDevCaptionColors()
    val expected =
      mapOf(
        "Đã lưu phiên" to scheme.onSurface,
        "Sprint review API · 42 phút · 3 người nói" to scheme.onSurfaceVariant,
        "Tên phiên" to scheme.onSurface,
        "Sprint review API" to scheme.onSurfaceVariant,
        "Nghe tiếp" to scheme.onPrimaryContainer,
        "Xem lại" to colors.onGrad,
      )
    val actual: Map<String, Color> =
      textLayouts().mapValues { (_, layout) -> layout.layoutInput.style.color }
    assertEquals(expected, actual)
  }
}
