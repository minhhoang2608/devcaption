package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The rename dialog and the export menu at a 200% font. Popups are their own windows and read the
 * font size of the device, so it is set there and not through LocalDensity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PopupFontScaleTest {
  @get:Rule val rule = createComposeRule()

  // With native graphics the focused field keeps the dialog's window busy and the test never idles.
  // Legacy graphics can't measure text, so here only position, size, touch area and label count.
  @Test
  @GraphicsMode(GraphicsMode.Mode.LEGACY)
  fun renameDialog_saveIsReachable() {
    rule.setContent { DevCaptionTheme { BusySessions() } }
    rule.onNodeWithTag("session_rename_1").performClick()
    for (tag in listOf("session_rename_field", "session_rename_save")) {
      rule.checkControl(hasTestTag(tag), tag)
    }
  }

  @Test
  fun exportMenu_formatsAreReachable() {
    rule.setContent { DevCaptionTheme { BusyTranscript() } }
    rule.onNodeWithTag("transcript_export").performClick()
    for (tag in listOf("transcript_export_txt", "transcript_export_md")) {
      rule.checkControl(hasTestTag(tag), tag)
    }
  }
}
