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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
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

  private fun assertIconLabel(tag: String, @StringRes label: Int) {
    rule.onNodeWithTag(tag).assertContentDescriptionEquals(context.getString(label))
  }

  private fun audit(vararg icons: Pair<String, Int>, screen: @Composable () -> Unit) {
    rule.showAt(1f, screen)
    icons.forEach { (tag, label) -> assertIconLabel(tag, label) }
    rule.auditControls()
  }

  @Test fun translate() = audit("translate_swap" to R.string.translate_swap) { BusyTranslate() }

  @Test fun live() = audit { BusyLive() }

  @Test
  fun historyTranslations() =
    audit(
      "history_star_1" to R.string.history_favorite,
      "history_delete_1" to R.string.history_delete,
    ) {
      BusyHistory()
    }

  @Test
  fun historySessions() = audit("session_rename_1" to R.string.session_rename) { BusySessions() }

  @Test
  fun transcript() =
    audit(
      "action_back" to R.string.action_back,
      "transcript_export" to R.string.transcript_export,
    ) {
      BusyTranscript()
    }

  @Test fun glossary() = audit("glossary_delete_1" to R.string.glossary_delete) { BusyGlossary() }

  @Test
  fun settings() =
    audit(
      "pref_model_up_1" to R.string.pref_move_up,
      "pref_model_down_1" to R.string.pref_move_down,
      "pref_model_remove_1" to R.string.pref_model_remove,
      "pref_catalog_add_0" to R.string.pref_model_add,
      "pref_vision_up_1" to R.string.pref_move_up,
      "pref_vision_remove_1" to R.string.pref_model_remove,
      "pref_vision_catalog_add_0" to R.string.pref_model_add,
    ) {
      BusySettings()
    }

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
    assertIconLabel("action_settings", R.string.action_settings)
    val expected =
      TopLevelTab.entries.map { it.testTag } + "action_settings" + "no_key_open_settings"
    assertEquals(emptySet<String>(), expected.toSet() - rule.auditControls())

    rule.onNodeWithTag("action_settings").performClick()
    assertIconLabel("action_back", R.string.action_back)
    rule.auditControls()
  }
}
