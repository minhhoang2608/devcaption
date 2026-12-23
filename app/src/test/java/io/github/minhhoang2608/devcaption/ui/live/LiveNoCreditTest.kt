package io.github.minhhoang2608.devcaption.ui.live

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.E2eSpeechScenario
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import io.github.minhhoang2608.devcaption.ui.nav.DevCaptionAppShell
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Trực tiếp when Deepgram has no credit (mockup LiveNoCredit), with the real session controller.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveNoCreditTest {
  @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

  private val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
  private val title = "Thêm key Soniox để nghe tiếp"
  private val body = "Hoặc nạp thêm credit Deepgram. Transcript của các phiên cũ vẫn còn nguyên."

  @Before
  fun setUp() {
    app.container = AppContainer(app, isE2E = true)
    app.container.e2eSpeechScenario = E2eSpeechScenario.DEEPGRAM_NO_CREDIT
    runBlocking { app.container.prefillE2eKeys() }
    shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
  }

  @After fun tearDown() = app.container.liveSessionController.stop()

  private fun waitForTag(tag: String) =
    rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

  private fun startListening() {
    waitForTag("live_idle")
    rule.onNodeWithTag("live_start_stop").performScrollTo().performClick()
  }

  private fun openLiveTab() {
    rule.setContent { DevCaptionTheme { DevCaptionAppShell() } }
    rule.onNodeWithTag("tab_live").performClick()
  }

  @Test
  fun noSonioxKey_showsTheBarAndTheHint_andOpensSettings() {
    openLiveTab()
    startListening()
    waitForTag("live_no_credit")
    rule.onNodeWithTag("live_speech_error_text").assertTextEquals("Hết credit Deepgram.")
    rule.onNodeWithTag("live_open_settings").assertTextEquals("Mở Cài đặt")
    rule
      .onNodeWithText(title)
      .assertIsDisplayed()
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule.onNodeWithText(body).assertIsDisplayed()
    rule.onNodeWithTag("live_idle").assertDoesNotExist()
    rule.onNodeWithTag("live_open_settings").performClick()
    waitForTag("screen_settings")
    // Back on the tab, the user can try again.
    rule.onNodeWithTag("action_back").performClick()
    startListening()
    waitForTag("live_no_credit")
  }

  @Test
  fun backFromAnotherApp_theStartButtonIsThereAgain() {
    rule.setContent { DevCaptionTheme { LiveRoute(onOpenSettings = {}, onOpenSession = {}) } }
    startListening()
    waitForTag("live_no_credit")
    val scenario = rule.activityRule.scenario
    scenario.moveToState(Lifecycle.State.CREATED)
    scenario.moveToState(Lifecycle.State.RESUMED)
    waitForTag("live_idle")
    rule.onNodeWithTag("live_no_credit").assertDoesNotExist()
    rule.onNodeWithText("Hết credit Deepgram.").assertIsDisplayed()
  }

  @Test
  fun savedSonioxKey_goesOnWithSoniox() {
    runBlocking { app.container.keyStore.save(KeyService.SONIOX, "sk-e2e-dummy") }
    openLiveTab()
    startListening()
    waitForTag("live_soniox_label")
    rule.onNodeWithTag("live_no_credit").assertDoesNotExist()
    rule.onNodeWithTag("live_speech_error").assertDoesNotExist()
    assertEquals(ListenState.Listening, app.container.liveSessionController.state.value)
  }

  @Test
  @Config(qualifiers = "w320dp-h470dp")
  fun doubleFont_cutsNoText() {
    val error =
      SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit, true)
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme { LiveScreen(LiveUiState(speechError = error), {}, {}, {}) }
      }
    }
    listOf("Hết credit Deepgram.", "Mở Cài đặt", title, body).forEach { text ->
      val node = rule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
      val out = mutableListOf<TextLayoutResult>()
      node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
      val paragraph = out.single().multiParagraph
      assertFalse("$text loses lines", paragraph.didExceedMaxLines)
      assertTrue("$text height", paragraph.height <= node.size.height + 1f)
      assertTrue("$text longest word", paragraph.minIntrinsicWidth <= node.size.width + 1f)
    }
    rule.onNodeWithText(body).performScrollTo().assertIsDisplayed()
  }
}
