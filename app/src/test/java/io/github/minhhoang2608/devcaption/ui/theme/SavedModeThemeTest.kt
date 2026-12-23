package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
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
class SavedModeThemeTest {
  @get:Rule val rule = createComposeRule()

  private val modes = MutableStateFlow(ThemeMode.AUTO)
  private val darkChanges = mutableListOf<Boolean>()

  /** Background of every composition, so a wrong first frame would show up. */
  private val backgrounds = mutableListOf<Color>()
  private val light = lightDevCaptionScheme().background
  private val dark = darkDevCaptionScheme().background

  private fun show(initial: ThemeMode = modes.value) =
    rule.setContent {
      SavedModeTheme(modes, initial, { darkChanges += it }) {
        backgrounds += MaterialTheme.colorScheme.background
        var text by remember { mutableStateOf("") }
        Column { TextField(text, { text = it }, Modifier.testTag("input")) }
      }
    }

  @Test
  fun isDarkFollowsThePhoneOnlyInAuto() {
    assertTrue(ThemeMode.AUTO.isDark(systemDark = true))
    assertFalse(ThemeMode.AUTO.isDark(systemDark = false))
    assertFalse(ThemeMode.LIGHT.isDark(systemDark = true))
    assertTrue(ThemeMode.DARK.isDark(systemDark = false))
  }

  @Test
  fun autoOnALightPhoneIsLight() {
    show()
    rule.runOnIdle { assertEquals(light, backgrounds.last()) }
  }

  @Test
  @Config(qualifiers = "night")
  fun autoOnADarkPhoneIsDark() {
    show()
    rule.runOnIdle { assertEquals(setOf(dark), backgrounds.toSet()) }
  }

  @Test
  fun firstCompositionUsesTheStoredMode() {
    modes.value = ThemeMode.DARK
    show()
    rule.runOnIdle {
      assertEquals(setOf(dark), backgrounds.toSet())
      assertEquals(listOf(true), darkChanges)
    }
  }

  @Test
  fun changingTheModeRecoloursInPlace_keepsTypedTextAndTheLiveSession() {
    val live = FakeLiveSessionController(TestScope())
    live.start()
    val session = live.sessionNumber.value
    show()
    rule.onNodeWithTag("input").performTextInput("chưa dịch xong")

    modes.value = ThemeMode.DARK
    rule.runOnIdle { assertEquals(dark, backgrounds.last()) }
    rule.onNodeWithTag("input").assertTextContains("chưa dịch xong")
    modes.value = ThemeMode.LIGHT
    rule.runOnIdle { assertEquals(light, backgrounds.last()) }
    rule.onNodeWithTag("input").assertTextContains("chưa dịch xong")

    assertEquals(listOf(false, true, false), darkChanges)
    assertEquals(ListenState.Listening, live.state.value)
    assertEquals(session, live.sessionNumber.value)
  }
}
