package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.ui.nav.DevCaptionAppShell
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
// The rounded top corners of a sheet are not hit-tested in the legacy mode.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EngineSheetTest {
  @get:Rule val rule = createComposeRule()

  private val picks = mutableListOf<TextEngine>()
  private var open by mutableStateOf(true)

  private fun show(
    engine: TextEngine = TextEngine.OPENROUTER,
    offlineOnly: Boolean = false,
    fontScale: Float = 1f,
  ) =
    rule.setContent {
      val density = LocalDensity.current.density
      CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
        DevCaptionTheme {
          if (open) {
            EngineSheet(engine, offlineOnly, 961, onPick = { picks += it }) { open = false }
          }
        }
      }
    }

  @Test
  fun showsBothEngines_andMarksThePickedOne() {
    show()
    rule.onNodeWithText("Dịch bằng").assertIsDisplayed()
    rule
      .onNodeWithTag("translate_engine_openrouter")
      .assertIsDisplayed()
      .assertIsSelected()
      .assertTextEquals("OpenRouter", "Hiểu ngữ cảnh IT. Hôm nay còn 961 lượt.")
    rule
      .onNodeWithTag("translate_engine_mlkit")
      .assertIsDisplayed()
      .assertIsNotSelected()
      .assertTextEquals("ML Kit (offline)", "Dịch ngay trên máy, không cần mạng.")
  }

  @Test
  fun pick_callsBack_andClosesTheSheet() {
    show()
    rule.onNodeWithTag("translate_engine_mlkit").performClick()
    rule.waitForIdle()
    assertEquals(listOf(TextEngine.MLKIT), picks)
    rule.onNodeWithTag("translate_engine_sheet").assertDoesNotExist()
  }

  @Test
  fun offlineOnly_locksOpenRouter() {
    show(TextEngine.MLKIT, offlineOnly = true)
    rule.onNodeWithTag("translate_engine_mlkit").assertIsSelected().assertIsEnabled()
    rule.onNodeWithTag("translate_engine_openrouter").assertIsNotEnabled().assertIsNotSelected()
  }

  @Test
  @Config(qualifiers = "w320dp-h470dp")
  fun largeFont_bothEnginesCanBeReached() {
    show(fontScale = 2f)
    rule.onNodeWithTag("translate_engine_mlkit").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("translate_engine_openrouter").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun chip_opensTheSheet_andThePickIsUsedForTheNextTranslation() {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    app.container = AppContainer(app, isE2E = true)
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          keyStore = InMemoryKeyStore(mapOf(KeyService.OPENROUTER to "sk-or-1234"))
        )
      }
    }
    waitForTag("top_chip_translate")
    // Not before setContent: the test dispatcher would handle it before NavHost has set its graph.
    rule.runOnUiThread {
      app.container.incomingTextBus.publish("The deployment failed on staging.", false)
    }
    rule.waitForIdle()
    val chip = rule.onNodeWithTag("top_chip_translate")
    chip.assertTextEquals("OpenRouter")
    val node = chip.fetchSemanticsNode()
    assertEquals("Dịch bằng", node.config[SemanticsActions.OnClick].label)
    assertTrue(node.touchBoundsInRoot.height >= with(rule.density) { 48.dp.toPx() } - 0.5f)
    rule.onNodeWithTag("translate_engine_sheet").assertDoesNotExist()

    chip.performClick()
    waitForTag("translate_engine_mlkit")
    rule.onNodeWithTag("translate_engine_openrouter").assertIsSelected()
    rule.onNodeWithTag("translate_engine_mlkit").performClick()
    rule.waitUntil(5_000) { count("translate_engine_sheet") == 0 }
    rule.onNodeWithTag("top_chip_translate").assertTextEquals("ML Kit")

    rule.onNodeWithTag("translate_button").performScrollTo().performClick()
    waitForTag("translate_source")
    val source = rule.onNodeWithTag("translate_source").fetchSemanticsNode()
    assertEquals(
      "ML Kit · offline",
      source.config.getOrNull(SemanticsProperties.Text)?.single()?.text,
    )
  }

  private fun noKeyShell(mlKit: Boolean, pack: Boolean): AppContainer {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val container = AppContainer(app, isE2E = true)
    app.container = container
    runBlocking {
      if (mlKit) container.settingsRepository.setTextEngine(TextEngine.MLKIT)
      if (pack) container.offlinePackManager.download()
    }
    rule.setContent { DevCaptionTheme { DevCaptionAppShell(keyStore = InMemoryKeyStore()) } }
    return container
  }

  @Test
  fun chip_switchesBackToMlKit_withoutKey() {
    noKeyShell(mlKit = true, pack = true)
    waitForTag("top_chip_translate")
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("top_chip_translate").assertTextEquals("ML Kit").performClick()
    waitForTag("translate_engine_openrouter")
    rule.onNodeWithTag("translate_engine_mlkit").assertIsSelected()
    rule.onNodeWithTag("translate_engine_openrouter").performClick()
    rule.waitUntil(5_000) { count("screen_no_key") > 0 }
    rule.onNodeWithTag("screen_translate").assertDoesNotExist()
    rule.onNodeWithTag("top_chip_translate").assertTextEquals("OpenRouter").performClick()
    waitForTag("translate_engine_sheet")
    rule.onNodeWithTag("translate_engine_openrouter").assertIsSelected()
    rule.onNodeWithTag("translate_engine_mlkit").performClick()
    rule.waitUntil(5_000) { count("screen_translate") > 0 }
    rule.onNodeWithTag("translate_engine_sheet").assertDoesNotExist()
    rule.onNodeWithTag("top_chip_translate").assertTextEquals("ML Kit")
  }

  @Test
  fun chip_whileGated_mlKitWithoutPack_staysOnKeyEntry() {
    noKeyShell(mlKit = true, pack = false)
    waitForTag("screen_no_key")
    rule.onNodeWithTag("screen_translate").assertDoesNotExist()
  }

  @Test
  fun newUserWithoutKey_hasNoChip() {
    noKeyShell(mlKit = false, pack = false)
    waitForTag("screen_no_key")
    rule.waitForIdle()
    assertEquals(0, count("top_chip_translate"))
  }

  private fun count(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().size

  private fun waitForTag(tag: String) = rule.waitUntil(5_000) { count(tag) > 0 }
}
