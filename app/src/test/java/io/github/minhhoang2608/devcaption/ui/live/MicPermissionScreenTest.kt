package io.github.minhhoang2608.devcaption.ui.live

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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
import io.github.minhhoang2608.devcaption.data.fake.FakeReadinessChecker
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.ReadinessInput
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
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

/** Trực tiếp without the microphone permission (mockup MicPermission), with the real route. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MicPermissionScreenTest {
  @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

  private val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
  private val title = "Cần quyền micro"
  private val body = "DevCaption cần micro để nghe cuộc họp và hiện phụ đề tiếng Việt."
  private val button = "Mở Cài đặt hệ thống"

  @Before
  fun setUp() {
    app.container = AppContainer(app, isE2E = true)
    (app.container.readinessChecker as FakeReadinessChecker).input =
      ReadinessInput(micGranted = false)
  }

  private fun showRoute() =
    rule.setContent { DevCaptionTheme { LiveRoute(onOpenSettings = {}, onOpenSession = {}) } }

  private fun waitForTag(tag: String) =
    rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

  private fun denyEarlier() = runBlocking { app.container.settingsRepository.setMicDenied(true) }

  @Test
  fun neverAsked_rowAsksTheSystem_andOnlyARefusalShowsTheScreen() {
    showRoute()
    waitForTag("live_ready_mic")
    rule.onNodeWithTag("live_mic_denied").assertDoesNotExist()
    rule.onNodeWithTag("live_ready_mic").performScrollTo().performClick()
    rule.waitForIdle()
    val request = shadowOf(rule.activity).lastRequestedPermission
    assertArrayEquals(arrayOf(Manifest.permission.RECORD_AUDIO), request.requestedPermissions)
    rule.runOnUiThread {
      rule.activity.onRequestPermissionsResult(
        request.requestCode,
        request.requestedPermissions,
        intArrayOf(PackageManager.PERMISSION_DENIED),
      )
    }
    waitForTag("live_mic_denied")
    rule.onNodeWithTag("live_idle").assertDoesNotExist()
  }

  @Test
  fun deniedEarlier_showsTheExplanationInTheMiddle() {
    denyEarlier()
    showRoute()
    waitForTag("live_mic_denied")
    rule
      .onNodeWithText(title)
      .assertIsDisplayed()
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    rule.onNodeWithText(body).assertIsDisplayed()
    rule.onNodeWithText(button).assertIsDisplayed().assertHasClickAction()
    val screen = rule.onNodeWithTag("live_mic_denied").getUnclippedBoundsInRoot()
    val pill = rule.onNodeWithTag("live_open_system_settings").getUnclippedBoundsInRoot()
    val pillMiddle = (pill.left + pill.right).value / 2
    assertEquals((screen.left + screen.right).value / 2, pillMiddle, 1f)
    // The content is centred, so the button is far above the lower edge.
    assertTrue("button ends at ${pill.bottom}", (screen.bottom - pill.bottom).value > 100)
  }

  @Test
  fun button_opensTheSystemSettingsOfThisApp() {
    denyEarlier()
    showRoute()
    waitForTag("live_mic_denied")
    rule.onNodeWithTag("live_open_system_settings").performClick()
    val started = shadowOf(rule.activity).nextStartedActivity
    assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
    assertEquals(Uri.parse("package:${app.packageName}"), started.data)
    assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
  }

  @Test
  fun grantInSystemSettings_opensTheNormalScreenOnReturn_withoutListening() {
    denyEarlier()
    showRoute()
    waitForTag("live_mic_denied")
    val scenario = rule.activityRule.scenario
    scenario.moveToState(Lifecycle.State.CREATED)
    shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
    scenario.moveToState(Lifecycle.State.RESUMED)
    waitForTag("live_idle")
    rule.onNodeWithTag("live_mic_denied").assertDoesNotExist()
    assertEquals(ListenState.Idle, app.container.liveSessionController.state.value)
  }

  @Test
  @Config(qualifiers = "w320dp-h470dp")
  fun doubleFont_cutsNoText_andTheButtonCanBeReached() {
    var opened = 0
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme { LiveScreen(LiveUiState(micDenied = true), {}, {}, { opened++ }) }
      }
    }
    listOf(title, body, button).forEach { text ->
      val node = rule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
      val out = mutableListOf<TextLayoutResult>()
      node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
      val paragraph = out.single().multiParagraph
      assertFalse("$text loses lines", paragraph.didExceedMaxLines)
      assertTrue("$text height", paragraph.height <= node.size.height + 1f)
      assertTrue("$text longest word", paragraph.minIntrinsicWidth <= node.size.width + 1f)
    }
    val pill = rule.onNodeWithTag("live_open_system_settings").performScrollTo()
    pill.assertIsDisplayed()
    // The density is 1 here, so pixels are dp.
    val touch = pill.fetchSemanticsNode().touchBoundsInRoot
    assertTrue("button is $touch", touch.height >= 48f && touch.width >= 48f)
    pill.performClick()
    assertEquals(1, opened)
  }
}
