package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * At a 200% font every control of the busy screens can be scrolled into view, keeps its 48dp target
 * and shows its whole text ([auditControls]). [LiveFontScaleTest] covers Trực tiếp.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FontScaleScreensTest {
  @get:Rule val rule = createComposeRule()

  /** The sweep must have met the screen's primary controls. */
  private fun assertAudited(vararg primary: String) {
    val audited = rule.auditControls()
    assertEquals(emptySet<String>(), primary.toSet() - audited)
  }

  @Test
  fun translate() {
    rule.showAt(2f) { BusyTranslate() }
    assertAudited(
      "translate_error_settings",
      "translate_swap",
      "translate_engine_openrouter",
      "translate_engine_mlkit",
      "translate_input",
      "translate_button",
      "translate_take_photo",
      "translate_pick_image",
      "translate_copy",
      "translate_favorite",
      "translate_keep_terms",
    )
  }

  @Test
  fun historyTranslations() {
    rule.showAt(2f) { BusyHistory() }
    assertAudited(
      "history_tab_translations",
      "history_tab_sessions",
      "history_search",
      "history_filter_favorites",
      "history_star_1",
      "history_delete_1",
    )
  }

  @Test
  fun historySessions() {
    rule.showAt(2f) { BusySessions() }
    assertAudited("sessions_search", "session_item_1", "session_rename_1")
  }

  @Test
  fun transcript() {
    rule.showAt(2f) { BusyTranscript() }
    assertAudited("action_back", "transcript_export", "transcript_search")
  }

  @Test
  fun glossary() {
    rule.showAt(2f) { BusyGlossary() }
    assertAudited(
      "glossary_search",
      "glossary_delete_1",
      "glossary_add",
      "glossary_import",
      "glossary_export",
    )
  }

  @Test
  fun settings() {
    rule.showAt(2f) { BusySettings() }
    assertAudited(
      "pref_theme_auto",
      "key_input_openrouter",
      "key_save_openrouter",
      "key_check_openrouter",
      "pref_model_up_1",
      "pref_model_add",
      "pref_catalog_add_0",
      "pref_vision_ai",
      "pref_vision_up_1",
      "pref_daily_cap",
      "pref_offline_only",
      "pref_show_latency",
      "pref_copy_latency",
      "pref_speech_source_auto",
      "pack_delete",
      "settings_stats",
    )
  }
}
