package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.ui.test.junit4.createComposeRule
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.PackState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * At a 200% font every control of the busy screens can be scrolled into view, keeps its 48dp target
 * and shows its whole text ([auditControls]). [LiveFontScaleTest] covers Trực tiếp and
 * [PopupFontScaleTest] what opens in its own window.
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
      "translate_error",
      "translate_error_settings",
      "translate_swap",
      "translate_clear",
      "translate_input",
      "translate_paste",
      "translate_button",
      "translate_take_photo",
      "translate_pick_image",
      "translate_copy",
      "translate_favorite",
      "translate_share",
      "translate_keep_terms",
    )
  }

  @Test
  fun translateEmpty() {
    rule.showAt(2f) { EmptyTranslate() }
    assertAudited("translate_input", "translate_button", "translate_recent_1")
  }

  @Test
  fun historyTranslations() {
    rule.showAt(2f) { BusyHistory() }
    assertAudited(
      "history_tab_translations",
      "history_tab_sessions",
      "history_search",
      "history_filter_all",
      "history_filter_favorites",
      "history_item_1",
      "history_star_1",
    )
  }

  @Test
  fun historySessions() {
    rule.showAt(2f) { BusySessions() }
    assertAudited("sessions_search", "session_item_1")
  }

  @Test
  fun transcript() {
    rule.showAt(2f) { BusyTranscript() }
    assertAudited("action_back", "transcript_rename", "transcript_export", "transcript_search")
  }

  @Test
  fun glossary() {
    rule.showAt(2f) { BusyGlossary() }
    assertAudited(
      "glossary_search",
      "glossary_filter_all",
      "glossary_filter_keep_en",
      "glossary_filter_translate_vi",
      "glossary_delete_1",
      "glossary_add",
    )
  }

  @Test
  fun settings() {
    rule.showAt(2f) { BusySettings() }
    rule.openSettingsEditors()
    assertAudited(
      "pref_theme_auto",
      "key_row_openrouter",
      "key_row_soniox",
      "settings_models",
      "settings_daily_cap",
      "pref_daily_cap",
      "pref_offline_only",
      "settings_pack",
      "pref_vision_ai",
      "settings_vision_models",
      "settings_speech_source",
      "pref_speech_source_auto",
      "pref_show_latency",
      "pref_copy_latency",
      "settings_stats",
      "settings_version",
    )
  }

  @Test fun keyEntry_openRouter() = auditKeyEntry(KeyService.OPENROUTER)

  @Test fun keyEntry_deepgram() = auditKeyEntry(KeyService.DEEPGRAM)

  private fun auditKeyEntry(service: KeyService) {
    rule.showAt(2f) { BusyKeyEntry(service) }
    assertAudited("key_entry_open_page", "key_entry_input", "key_entry_save")
  }

  @Test
  fun settingsKeySheet() {
    rule.showAt(2f) { BusyKeySheet() }
    assertAudited("key_input_openrouter", "key_check_openrouter", "key_save_openrouter")
  }

  @Test
  fun settingsModels() {
    rule.showAt(2f) { BusyModels(ModelListKind.TRANSLATE) }
    assertAudited("pref_model_menu_0", "pref_model_menu_2", "model_add_open")
  }

  @Test
  fun settingsVisionModels() {
    rule.showAt(2f) { BusyModels(ModelListKind.VISION) }
    assertAudited("pref_vision_model_menu_0", "pref_vision_model_menu_1", "model_add_open")
  }

  @Test
  fun settingsModelSheet() {
    rule.showAt(2f) { BusyModelSheet() }
    assertAudited("pref_model_id_input", "pref_model_add", "pref_catalog_add_0")
  }

  @Test
  fun settingsPack_downloaded() {
    rule.showAt(2f) { BusyPack(PackState.Downloaded) }
    assertAudited("pack_delete")
  }

  @Test
  fun settingsPack_notDownloaded() {
    rule.showAt(2f) { BusyPack(PackState.NotDownloaded) }
    assertAudited("pack_download")
  }
}
