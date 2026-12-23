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
import io.github.minhhoang2608.devcaption.data.fake.FakeLiveSessionController
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveSessionController
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.ui.nav.DevCaptionAppShell
import io.github.minhhoang2608.devcaption.ui.nav.TopLevelTab
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

  @Test
  fun live() =
    audit(
      "live_minimise" to string(R.string.live_minimise),
      "live_start_stop" to string(R.string.live_stop),
    ) {
      BusyLive()
    }

  @Test fun liveCaptions() = audit { BusyLiveCaptions() }

  @Test fun keyEntry_openRouter() = audit { BusyKeyEntry(KeyService.OPENROUTER) }

  @Test fun keyEntry_deepgram() = audit { BusyKeyEntry(KeyService.DEEPGRAM) }

  @Test
  fun historyTranslations() =
    audit("history_star_1" to string(R.string.history_favorite)) { BusyHistory() }

  @Test fun historySessions() = audit { BusySessions() }

  @Test
  fun transcript() =
    audit(
      "action_back" to string(R.string.action_back),
      "transcript_rename" to string(R.string.session_rename),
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

  /** A session whose state only the test changes. */
  private class StillSession(
    override val state: MutableStateFlow<ListenState> = MutableStateFlow(ListenState.Idle),
    override val elapsedSeconds: StateFlow<Int> = MutableStateFlow(3725),
  ) : LiveSessionController by FakeLiveSessionController(MainScope())

  /**
   * Tab bar, gear and the page that asks for a key, the same with the bar of a running session,
   * then the back button of Cài đặt.
   */
  private fun auditShell(fontScale: Float) {
    val session = StillSession()
    rule.showAt(fontScale) {
      DevCaptionAppShell(
        keyStore = InMemoryKeyStore(),
        historyRepository = FakeHistoryRepository(),
        sessionRepository = FakeSessionRepository(),
        liveSessionController = session,
        settingsContent = { _ -> Box(Modifier.fillMaxSize().testTag("screen_settings")) },
      )
    }
    assertIconLabel("action_settings", string(R.string.action_settings))
    // The key gate reads the keys and the offline settings before it shows the page.
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("screen_no_key").fetchSemanticsNodes().isNotEmpty()
    }
    val expected =
      TopLevelTab.entries.map { it.testTag } +
        listOf("action_settings", "key_entry_open_page", "key_entry_input", "key_entry_save")
    assertEquals(emptySet<String>(), expected.toSet() - rule.auditControls())

    session.state.value = ListenState.Listening
    rule.waitForIdle()
    assertEquals(emptySet<String>(), expected.toSet() + "listening_bar" - rule.auditControls())

    rule.onNodeWithTag("action_settings").performClick()
    assertIconLabel("action_back", string(R.string.action_back))
    rule.auditControls()
  }
}
