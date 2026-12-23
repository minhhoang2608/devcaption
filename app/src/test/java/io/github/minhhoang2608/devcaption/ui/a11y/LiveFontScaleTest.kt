package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import io.github.minhhoang2608.devcaption.ui.live.LiveScreen
import io.github.minhhoang2608.devcaption.ui.live.LiveUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Trực tiếp at a 200% font: every control is reachable, 48dp and shows its whole text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveFontScaleTest {
  @get:Rule val rule = createComposeRule()

  private fun audit(state: LiveUiState): Set<String> {
    rule.showAt(2f) { LiveScreen(state, {}, {}, {}) }
    return rule.auditControls()
  }

  @Test
  fun idle_startButton() {
    assertTrue("live_start_stop" in audit(LiveUiState()))
  }

  @Test
  fun idle_rowsToFixAndLatestSession() {
    rule.showAt(2f) { BusyLiveIdle() }
    val expected = listOf("live_start_stop", "live_ready_mic", "live_ready_speech", "live_continue")
    assertTrue(rule.auditControls().containsAll(expected))
  }

  @Test
  fun listening_controlBar() {
    val audited = audit(LiveUiState(listen = ListenState.Listening))
    assertTrue(audited.containsAll(listOf("live_minimise", "live_start_stop", "live_text_size")))
    // Press and hold, so it has no click action and the sweep does not see it.
    rule.checkControl(hasTestTag("live_self_speaking"), "live_self_speaking")
  }

  @Test
  fun busyListening_speakerNameAndHeldSelfSpeakingButton() {
    rule.showAt(2f) { BusyLive() }
    val audited = rule.auditControls()
    assertTrue(audited.containsAll(listOf("live_minimise", "live_start_stop", "caption_speaker")))
    rule.checkControl(hasTestTag("live_self_speaking"), "live_self_speaking")
  }

  // Tall enough for every caption, see BusyLiveCaptions.
  @Test
  @Config(qualifiers = "w360dp-h1600dp")
  fun captionCards_everySpeakerName() {
    rule.showAt(2f) { BusyLiveCaptions() }
    rule.onAllNodesWithTag("caption_speaker").assertCountEquals(3)
    assertTrue("caption_speaker" in rule.auditControls())
  }

  @Test
  fun speechError_openSettingsAction() {
    val error = SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.NoKey)
    val audited = audit(LiveUiState(speechError = error))
    assertTrue(audited.containsAll(listOf("live_open_settings", "live_start_stop")))
  }

  @Test
  fun noCredit_openSettingsAction() {
    val error =
      SpeechUnavailable(ActiveSpeechEngine.DEEPGRAM, SpeechUnavailableCause.OutOfCredit, true)
    assertTrue("live_open_settings" in audit(LiveUiState(speechError = error)))
  }

  @Test
  fun micDenied_settingsButton() {
    assertTrue("live_open_system_settings" in audit(LiveUiState(micDenied = true)))
  }
}
