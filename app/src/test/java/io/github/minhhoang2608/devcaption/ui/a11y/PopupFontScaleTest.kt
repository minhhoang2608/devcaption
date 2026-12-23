package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.ui.live.SpeakerDialog
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.translate.EngineSheet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Dialogs, menus and bottom sheets at a 200% font. They are their own windows and read the font
 * size of the device, so it is set there and not through LocalDensity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PopupFontScaleTest {
  @get:Rule val rule = createComposeRule()

  // On a screen 360dp or 411dp wide this dialog never gets idle in Robolectric (the cause is not
  // known), on 320dp it does. The narrow screen is also the harder case for the text and buttons.
  @Test
  @Config(qualifiers = "w320dp-h640dp")
  fun renameDialog_saveIsReachable() {
    rule.setContent { DevCaptionTheme { BusyTranscript() } }
    rule.onNodeWithTag("transcript_rename").performClick()
    check("session_rename_field", "session_rename_cancel", "session_rename_save")
  }

  @Test
  @Config(qualifiers = "w320dp-h640dp")
  fun speakerDialog_everyControlIsReachable() {
    rule.setContent {
      DevCaptionTheme { SpeakerDialog("Người 2", "", false, onDismiss = {}, onSave = { _, _ -> }) }
    }
    check("speaker_name_field", "speaker_me_switch", "speaker_cancel", "speaker_save")
  }

  @Test
  fun exportSheet_formatsAreReachable() {
    rule.setContent { DevCaptionTheme { BusyTranscript() } }
    rule.onNodeWithTag("transcript_export").performClick()
    check("transcript_export_txt", "transcript_export_md")
  }

  @Test
  fun modelMenu_actionsAreReachable() {
    rule.setContent { DevCaptionTheme { BusyModels(ModelListKind.TRANSLATE) } }
    rule.onNodeWithTag("pref_model_menu_1").performScrollTo().performClick()
    check("pref_model_up_1", "pref_model_down_1", "pref_model_remove_1")
  }

  @Test
  fun engineSheet_enginesAreReachable() {
    rule.setContent { DevCaptionTheme { EngineSheet(TextEngine.OPENROUTER, false, 961, {}, {}) } }
    check("translate_engine_openrouter", "translate_engine_mlkit")
  }

  @Test
  fun glossaryCsvSheet_importAndExportAreReachable() {
    rule.setContent { DevCaptionTheme { BusyGlossary(csvSheetOpen = true) } }
    check("glossary_import", "glossary_export")
  }

  private fun check(vararg tags: String) = tags.forEach { rule.checkControl(hasTestTag(it), it) }
}
