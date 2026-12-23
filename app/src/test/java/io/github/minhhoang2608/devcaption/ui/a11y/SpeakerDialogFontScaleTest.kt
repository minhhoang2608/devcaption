package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import io.github.minhhoang2608.devcaption.ui.live.SpeakerDialog
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The rename dialog of a speaker at a 200% font, on a narrow phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpeakerDialogFontScaleTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun everyControlIsReachable() {
    rule.setContent {
      DevCaptionTheme { SpeakerDialog("Người 2", "", false, onDismiss = {}, onSave = { _, _ -> }) }
    }
    listOf("speaker_name_field", "speaker_me_switch", "speaker_cancel", "speaker_save").forEach {
      rule.checkControl(hasTestTag(it), it)
    }
  }
}
