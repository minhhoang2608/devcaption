package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveSelfSpeakingTest {
  @get:Rule val rule = createComposeRule()

  private val fake =
    FakeLiveSessionController(CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

  private fun show() {
    val vm = LiveViewModel(fake, FakeSettingsRepository())
    fake.start()
    rule.setContent {
      val state = vm.state.collectAsState()
      DevCaptionTheme { LiveScreen(state.value, {}, {}, {}, onSelfSpeaking = vm::onSelfSpeaking) }
    }
    rule.waitForIdle()
  }

  @Test
  fun holdPausesAndReleaseResumes() {
    show()
    rule.onNodeWithTag("live_self_speaking").assertIsDisplayed()
    rule.onNodeWithTag("live_self_speaking_status").assertDoesNotExist()
    assertFalse(
      rule
        .onNodeWithTag("live_self_speaking")
        .fetchSemanticsNode()
        .config
        .contains(SemanticsProperties.StateDescription)
    )
    rule.onNodeWithTag("live_self_speaking").performTouchInput { down(center) }
    rule.waitForIdle()
    assertTrue(fake.selfSpeaking.value)
    rule.onNodeWithTag("live_self_speaking_status").assertIsDisplayed()
    assertEquals(
      "Đang tạm ngừng nghe, thả nút để tiếp tục",
      rule
        .onNodeWithTag("live_self_speaking")
        .fetchSemanticsNode()
        .config[SemanticsProperties.StateDescription],
    )
    rule.onNodeWithTag("live_self_speaking").performTouchInput { up() }
    rule.waitForIdle()
    assertFalse(fake.selfSpeaking.value)
    rule.onNodeWithTag("live_self_speaking_status").assertDoesNotExist()
    assertEquals(ListenState.Listening, fake.state.value)
  }

  @Test
  fun cancelResumes() {
    show()
    rule.onNodeWithTag("live_self_speaking").performTouchInput { down(center) }
    rule.waitForIdle()
    assertTrue(fake.selfSpeaking.value)
    rule.onNodeWithTag("live_self_speaking").performTouchInput { cancel() }
    rule.waitForIdle()
    assertFalse(fake.selfSpeaking.value)
    rule.onNodeWithTag("live_self_speaking_status").assertDoesNotExist()
  }

  @Test
  fun fingerLeavingBoundsResumes() {
    show()
    rule.onNodeWithTag("live_self_speaking").performTouchInput { down(center) }
    rule.waitForIdle()
    assertTrue(fake.selfSpeaking.value)
    rule.onNodeWithTag("live_self_speaking").performTouchInput {
      moveTo(Offset(center.x, center.y + 2000f))
      up()
    }
    rule.waitForIdle()
    assertFalse(fake.selfSpeaking.value)
  }

  @Test
  fun pausedFromTheNotification_showsBar_andResumeButtonListensAgain() {
    val vm = LiveViewModel(fake, FakeSettingsRepository())
    fake.start()
    rule.setContent {
      val state = vm.state.collectAsState()
      DevCaptionTheme { LiveScreen(state.value, {}, {}, {}, onResume = vm::onResume) }
    }
    rule.onNodeWithTag("live_paused_bar").assertDoesNotExist()
    fake.pause()
    rule.waitForIdle()
    rule.onNodeWithTag("live_paused_bar").assertIsDisplayed().assertTextEquals("Đã tạm dừng nghe")
    rule.onNodeWithTag("live_resume").performClick()
    rule.waitForIdle()
    assertEquals(ListenState.Listening, fake.state.value)
    rule.onNodeWithTag("live_paused_bar").assertDoesNotExist()
  }
}
