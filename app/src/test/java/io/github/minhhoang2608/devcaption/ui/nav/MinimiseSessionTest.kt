package io.github.minhhoang2608.devcaption.ui.nav

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** Leaving a running session for another tab and coming back (mockup LiveMiniBar). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MinimiseSessionTest {
  @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

  private lateinit var live: LiveSessionController

  @Before
  fun setUp() {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    app.container = AppContainer(app, isE2E = true)
    runBlocking { app.container.prefillE2eKeys() }
    shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
    live = app.container.liveSessionController
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          windowInsets = WindowInsets(0.dp),
          historyRepository = FakeHistoryRepository(),
          sessionRepository = FakeSessionRepository(),
        )
      }
    }
  }

  @After fun tearDown() = rule.runOnUiThread { live.stop() }

  private fun waitForTag(tag: String) =
    rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

  /** Opens Trực tiếp from [tab] and starts a session. */
  private fun listenFrom(tab: String) {
    rule.onNodeWithTag(tab).performClick()
    rule.onNodeWithTag("tab_live").performClick()
    waitForTag("live_idle")
    rule.runOnUiThread { live.start() }
    waitForTag("live_minimise")
  }

  private fun pressBack() {
    rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
    rule.waitForIdle()
  }

  private fun assertMinimisedOn(screen: String, tab: String) {
    waitForTag(screen)
    rule.onNodeWithTag("screen_live").assertDoesNotExist()
    rule.onNodeWithTag(tab).assertIsSelected()
    rule.onNodeWithTag("listening_bar").assertIsDisplayed()
    assertEquals(ListenState.Listening, live.state.value)
  }

  @Test
  fun minimise_returnsToTheTabOpenBefore_andTheSessionGoesOn() {
    listenFrom("tab_history")
    rule.onNodeWithTag("live_minimise").performClick()
    assertMinimisedOn("screen_history", "tab_history")
    // The tab before this visit counts, not the one before the first visit.
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.onNodeWithTag("listening_bar").performClick()
    waitForTag("live_control_bar")
    rule.onNodeWithTag("live_minimise").performClick()
    assertMinimisedOn("screen_glossary", "tab_glossary")
  }

  @Test
  fun back_returnsToTheTabOpenBefore_andTheSessionGoesOn() {
    listenFrom("tab_glossary")
    pressBack()
    assertMinimisedOn("screen_glossary", "tab_glossary")
  }

  /** NavHost has a back handler too, and coming to the front registers all handlers again. */
  @Test
  fun back_afterTheAppWasInTheBackground_stillReturnsToTheTabOpenBefore() {
    listenFrom("tab_history")
    rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
    rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    waitForTag("live_control_bar")
    pressBack()
    assertMinimisedOn("screen_history", "tab_history")
  }

  @Test
  fun closingTheTextSizeSheet_staysInTheSession_andKeepsTheTabOpenBefore() {
    listenFrom("tab_history")
    rule.onNodeWithTag("live_text_size").performClick()
    waitForTag("live_text_size_sheet")
    rule.runOnUiThread {
      (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
    }
    rule.waitForIdle()
    rule.onNodeWithTag("live_text_size_sheet").assertDoesNotExist()
    rule.onNodeWithTag("live_minimise").performClick()
    assertMinimisedOn("screen_history", "tab_history")
  }

  @Test
  fun openingSettingsWhileListening_keepsTheTabOpenBefore() {
    listenFrom("tab_history")
    rule.onNodeWithTag("live_minimise").performClick()
    waitForTag("action_settings")
    rule.onNodeWithTag("action_settings").performClick()
    waitForTag("screen_settings")
    pressBack()
    assertMinimisedOn("screen_history", "tab_history")
    rule.onNodeWithTag("listening_bar").performClick()
    waitForTag("live_minimise")
    rule.onNodeWithTag("live_minimise").performClick()
    assertMinimisedOn("screen_history", "tab_history")
  }

  @Test
  fun bar_showsTheRunningTimerAboveTheTabBar_onTheOtherTabsOnly() {
    rule.onNodeWithTag("listening_bar").assertDoesNotExist()
    listenFrom("tab_translate")
    rule.onNodeWithTag("listening_bar").assertDoesNotExist()
    rule.onNodeWithTag("live_minimise").performClick()
    listOf("translate", "history", "glossary").forEach { name ->
      rule.onNodeWithTag("tab_$name").performClick()
      assertMinimisedOn("screen_$name", "tab_$name")
      val bar = rule.onNodeWithTag("listening_bar").getUnclippedBoundsInRoot()
      val tab = rule.onNodeWithTag("tab_$name").getUnclippedBoundsInRoot()
      val screen = rule.onNodeWithTag("screen_$name").getUnclippedBoundsInRoot()
      assertTrue("$name: bar above the tabs", bar.bottom <= tab.top)
      // The page runs behind the bars; the bottom inset keeps its last row clear.
      assertTrue("$name: page reaches the bar", screen.bottom >= bar.top)
      // The timer goes on on this tab.
      val seen = live.elapsedSeconds.value
      rule.waitUntil(10_000) { barSeconds() > seen }
    }
    rule.runOnUiThread { live.stop() }
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("listening_bar").fetchSemanticsNodes().isEmpty()
    }
    rule.onNodeWithTag("tab_live").performClick()
    waitForTag("live_idle")
    rule.onNodeWithTag("listening_bar").assertDoesNotExist()
  }

  private fun barSeconds(): Int {
    val (minutes, seconds) =
      rule
        .onNodeWithTag("listening_bar_timer", useUnmergedTree = true)
        .fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .joinToString("")
        .split(":")
    return minutes.toInt() * 60 + seconds.toInt()
  }

  @Test
  fun barAndTab_leadBackToTheSameCaptions() {
    val caption = "Can we move the release to Thursday?"
    fun waitForCaption() =
      rule.waitUntil(15_000) {
        rule.onAllNodesWithText(caption, substring = true).fetchSemanticsNodes().isNotEmpty()
      }
    listenFrom("tab_translate")
    waitForCaption()
    val session = live.sessionNumber.value
    val ids = live.captions.value.filterNot { it.isInterim }.map { it.id }
    listOf("listening_bar", "tab_live").forEach { wayBack ->
      rule.onNodeWithTag("live_minimise").performClick()
      waitForTag("listening_bar")
      rule.onNodeWithTag(wayBack).performClick()
      waitForTag("live_control_bar")
      waitForCaption()
      rule.onNodeWithTag("listening_bar").assertDoesNotExist()
      assertEquals(session, live.sessionNumber.value)
      assertEquals(ids, live.captions.value.map { it.id }.take(ids.size))
    }
  }
}
