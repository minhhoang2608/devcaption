package io.github.minhhoang2608.devcaption.ui.a11y

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.ui.nav.DevCaptionAppShell
import io.github.minhhoang2608.devcaption.ui.nav.TopLevelTab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every clickable node takes touches on 48 x 48 dp and has a label, and the icon-only buttons say
 * the expected words in TalkBack. [FontScaleScreensTest] runs the same sweep at a 200% font.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchTargetAndLabelsTest {
  @get:Rule val rule = createComposeRule()

  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun string(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)

  private fun assertIconLabel(tag: String, label: String) {
    rule.onNodeWithTag(tag).assertContentDescriptionEquals(label)
  }

  private fun audit(vararg icons: Pair<String, String>, screen: @Composable () -> Unit) {
    rule.showAt(1f, screen)
    icons.forEach { (tag, label) -> assertIconLabel(tag, label) }
    rule.auditControls()
  }

  @Test
  fun translate() =
    audit(
      "translate_swap" to string(R.string.translate_swap),
      "translate_clear" to string(R.string.translate_clear),
      "translate_paste" to string(R.string.translate_paste),
      "translate_take_photo" to string(R.string.translate_take_photo),
      "translate_pick_image" to string(R.string.translate_pick_image),
      "translate_favorite" to string(R.string.history_favorite),
      "translate_share" to string(R.string.translate_share),
    ) {
      BusyTranslate()
    }

  @Test fun translateEmpty() = audit { EmptyTranslate() }

  @Test fun liveIdle() = audit { BusyLiveIdle() }

  @Test fun live() = audit("live_start_stop" to string(R.string.live_stop)) { BusyLive() }

  @Test
  fun historyTranslations() =
    audit("history_star_1" to string(R.string.history_favorite)) { BusyHistory() }

  @Test
  fun historySessions() =
    audit("session_rename_1" to string(R.string.session_rename)) { BusySessions() }

  @Test
  fun transcript() =
    audit(
      "action_back" to string(R.string.action_back),
      "transcript_export" to string(R.string.transcript_export),
    ) {
      BusyTranscript()
    }

  @Test
  fun glossary() = audit("glossary_delete_1" to string(R.string.glossary_delete)) { BusyGlossary() }

  @Test
  fun settings() {
    rule.showAt(1f) { BusySettings() }
    rule.openSettingsEditors()
    rule.auditControls()
  }

  @Test fun settingsKeySheet() = audit { BusyKeySheet() }

  @Test
  fun settingsModels() =
    audit("pref_model_menu_1" to string(R.string.settings_model_menu, "b/two:free")) {
      BusyModels(ModelListKind.TRANSLATE)
    }

  @Test
  fun settingsVisionModels() =
    audit("pref_vision_model_menu_1" to string(R.string.settings_model_menu, "v/two:free")) {
      BusyModels(ModelListKind.VISION)
    }

  @Test fun settingsModelSheet() = audit { BusyModelSheet() }

  @Test fun settingsPack_downloaded() = audit { BusyPack(PackState.Downloaded) }

  @Test fun settingsPack_notDownloaded() = audit { BusyPack(PackState.NotDownloaded) }

  @Test fun shell() = auditShell(1f)

  @Test fun shell_at200Percent() = auditShell(2f)

  /** Tab bar, gear and the "no key" guide, then the back button of Cài đặt. */
  private fun auditShell(fontScale: Float) {
    rule.showAt(fontScale) {
      DevCaptionAppShell(
        keyStore = InMemoryKeyStore(),
        historyRepository = FakeHistoryRepository(),
        sessionRepository = FakeSessionRepository(),
        settingsContent = { _ -> Box(Modifier.fillMaxSize().testTag("screen_settings")) },
      )
    }
    assertIconLabel("action_settings", string(R.string.action_settings))
    // The key gate reads the keys and the offline settings before it shows the guide.
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("screen_no_key").fetchSemanticsNodes().isNotEmpty()
    }
    val expected =
      TopLevelTab.entries.map { it.testTag } + "action_settings" + "no_key_open_settings"
    assertEquals(emptySet<String>(), expected.toSet() - rule.auditControls())

    rule.onNodeWithTag("action_settings").performClick()
    assertIconLabel("action_back", string(R.string.action_back))
    rule.auditControls()
  }
}
