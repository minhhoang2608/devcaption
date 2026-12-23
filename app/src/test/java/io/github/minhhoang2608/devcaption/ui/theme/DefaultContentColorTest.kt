package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Scaffold
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DefaultContentColorTest {
  @get:Rule val rule = createComposeRule()

  private fun capture(dark: Boolean): Pair<Color, Color> {
    var plain = Color.Unspecified
    var onButton = Color.Unspecified
    rule.setContent {
      DevCaptionTheme(darkTheme = dark) {
        // Same shape as the app shell: a transparent Scaffold gives no content colour of its own.
        Scaffold(containerColor = Color.Transparent) { padding ->
          padding.calculateTopPadding()
          plain = LocalContentColor.current
          Button(onClick = {}) { onButton = LocalContentColor.current }
        }
      }
    }
    rule.waitForIdle()
    return plain to onButton
  }

  @Test
  fun defaultContentColor_isOnSurface_inLight() {
    val (plain, button) = capture(dark = false)
    assertEquals(lightDevCaptionScheme().onSurface, plain)
    assertEquals(lightDevCaptionScheme().onPrimary, button)
  }

  @Test
  fun defaultContentColor_isOnSurface_inDark() {
    val (plain, button) = capture(dark = true)
    assertEquals(darkDevCaptionScheme().onSurface, plain)
    assertEquals(darkDevCaptionScheme().onPrimary, button)
  }
}
