package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.ui.live.LiveScreen
import io.github.minhhoang2608.devcaption.ui.live.LiveUiState
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveFontScaleTest {
  @get:Rule val rule = createComposeRule()

  private fun show(state: LiveUiState, scale: Float) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
        DevCaptionTheme { Box(Modifier.size(360.dp, 640.dp)) { LiveScreen(state, {}, {}, {}) } }
      }
    }

  @Test
  fun idle_startButton_reachableAndTall_at200Percent() {
    show(LiveUiState(), 2f)
    rule.onNodeWithTag("live_start_stop").assertIsDisplayed()
    rule.onNodeWithTag("live_start_stop").assertHeightIsAtLeast(48.dp)
  }

  @Test
  fun listening_stopButton_reachable_at200Percent() {
    show(LiveUiState(listen = ListenState.Listening), 2f)
    rule.onNodeWithTag("live_start_stop").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
  }

  @Test
  fun micDenied_settingsButton_reachableAndGrows_at200Percent() {
    show(LiveUiState(micDenied = true), 2f)
    rule.onNodeWithTag("live_open_system_settings").performScrollTo().assertIsDisplayed()
    val h = rule.onNodeWithTag("live_open_system_settings").getUnclippedBoundsInRoot()
    assertTrue(h.bottom - h.top >= 48.dp)
  }
}
