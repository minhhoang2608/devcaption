package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppShellTest {
  @get:Rule val rule = createComposeRule()

  private val bothKeys =
    mapOf(KeyService.OPENROUTER to "sk-or-1234", KeyService.DEEPGRAM to "dg-key-1234")

  private fun show(
    keys: Map<KeyService, String> = bothKeys,
    windowInsets: WindowInsets = WindowInsets(0.dp),
  ) =
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          windowInsets = windowInsets,
          keyStore = InMemoryKeyStore(keys),
          historyRepository = FakeHistoryRepository(),
          sessionRepository = FakeSessionRepository(),
        )
      }
    }

  @Test
  fun bottomBar_showsThreeTabs() {
    show()
    rule.onNodeWithTag("tab_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_live").assertIsDisplayed()
    rule.onNodeWithTag("tab_glossary").assertIsDisplayed()
    // "Dịch" also appears as the top-bar title on the start tab, so match the tab nodes' text.
    rule.onNodeWithText("Trực tiếp").assertIsDisplayed()
    rule.onNodeWithText("Thuật ngữ").assertIsDisplayed()
  }

  @Test
  fun topBar_showsSettingsGear_withContentDescription() {
    show()
    rule.onNodeWithContentDescription("Cài đặt").assertIsDisplayed().assertHasClickAction()
  }

  @Test
  fun timerChip_showsOnLiveTabOnly() {
    show()
    rule.onNodeWithTag("live_timer").assertDoesNotExist()
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithTag("live_timer").assertIsDisplayed()
    rule.onNodeWithTag("top_chip_translate").assertDoesNotExist()
    rule.onNodeWithTag("top_chip_glossary").assertDoesNotExist()
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.onNodeWithTag("live_timer").assertDoesNotExist()
  }

  @Test
  fun translateTab_showsSourceChip() {
    show()
    rule
      .onNodeWithTag("top_chip_translate")
      .assertIsDisplayed()
      .assertTextEquals("OpenRouter · free")
    rule.onNodeWithTag("top_chip_glossary").assertDoesNotExist()
  }

  @Test
  fun glossaryTab_showsCountChip() {
    show()
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.waitForIdle()
    rule
      .onNodeWithTag("top_chip_glossary")
      .assertIsDisplayed()
      .assertTextContains("mục", substring = true)
    rule.onNodeWithTag("top_chip_translate").assertDoesNotExist()
  }

  @Test
  fun tappingEachTab_showsItsScreen() {
    show()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithTag("screen_live").assertIsDisplayed()
    rule.onNodeWithTag("screen_translate").assertDoesNotExist()
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.onNodeWithTag("screen_glossary").assertIsDisplayed()
    rule.onNodeWithTag("screen_live").assertDoesNotExist()
    rule.onNodeWithTag("tab_translate").performClick()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
  }

  @Test
  fun historyTab_opensHistory() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("screen_history").assertIsDisplayed()
    rule.onNodeWithTag("top_bar_title").assertTextEquals("Lịch sử")
    rule.onNodeWithTag("tab_live").assertIsDisplayed()
  }

  @Test
  fun bottomBar_showsFourTabsInOrder() {
    show()
    val tabs = listOf("tab_translate", "tab_live", "tab_history", "tab_glossary")
    val labels = listOf("Dịch", "Trực tiếp", "Lịch sử", "Thuật ngữ")
    val lefts =
      tabs.mapIndexed { i, tag ->
        rule.onNodeWithTag(tag).assertIsDisplayed()
        rule
          .onNode(hasText(labels[i]) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
          .assertIsDisplayed()
        rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left
      }
    assertEquals(lefts.sorted(), lefts)
  }

  @Test
  fun everyTab_showsTitleAndGear_noHistoryAction() {
    show()
    listOf(
        "tab_translate" to "Dịch",
        "tab_live" to "Trực tiếp",
        "tab_history" to "Lịch sử",
        "tab_glossary" to "Thuật ngữ",
      )
      .forEach { (tag, label) ->
        rule.onNodeWithTag(tag).performClick()
        rule.onNodeWithTag("top_bar_title").assertTextEquals(label)
        rule.onNodeWithContentDescription("Cài đặt").assertIsDisplayed().assertHasClickAction()
        rule.onNodeWithTag("action_history").assertDoesNotExist()
      }
  }

  @Test
  fun titleTop_isIdenticalOnAllTabs_andContentStartsAtTopBarBottom() {
    show(windowInsets = WindowInsets(top = 24.dp))
    val density = rule.density
    val minTop = with(density) { 24.dp.toPx() }
    val rows =
      listOf(
          "tab_translate" to "screen_translate",
          "tab_live" to "screen_live",
          "tab_history" to "screen_history",
          "tab_glossary" to "screen_glossary",
        )
        .map { (tab, screen) ->
          rule.onNodeWithTag(tab).performClick()
          rule.waitForIdle()
          val title = rule.onNodeWithTag("top_bar_title").fetchSemanticsNode().boundsInRoot.top
          val barBottom = rule.onNodeWithTag("top_bar").fetchSemanticsNode().boundsInRoot.bottom
          val contentTop = rule.onNodeWithTag(screen).fetchSemanticsNode().boundsInRoot.top
          Triple(title, barBottom, contentTop)
        }
    assertEquals(1, rows.map { it.first }.distinct().size)
    assertTrue(rows.first().first >= minTop)
    // Content starts exactly at the top bar's bottom edge: no second status-bar inset below it.
    rows.forEach { assertEquals(it.second, it.third, 0.5f) }
  }

  @Test
  fun sessionCard_opensTranscript_backReturnsToHistory() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.onNodeWithTag("session_item_1").performClick()
    rule.onNodeWithTag("screen_transcript").assertIsDisplayed()
    rule.onNodeWithContentDescription("session:1").assertIsDisplayed()
    rule.onNodeWithTag("transcript_segment_1").assertIsDisplayed()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("screen_history").assertIsDisplayed()
  }

  @Test
  fun gear_opensSettings_backReturns() {
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          keyStore = InMemoryKeyStore(bothKeys),
          historyRepository = FakeHistoryRepository(),
          sessionRepository = FakeSessionRepository(),
          settingsContent = { _ -> Box(Modifier.fillMaxSize().testTag("screen_settings")) },
        )
      }
    }
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("screen_settings").assertExists()
    rule.onNodeWithTag("tab_live").assertDoesNotExist()
    rule.onNodeWithText("Cài đặt").assertIsDisplayed()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_live").assertIsDisplayed()
  }

  @Test
  fun settingsOpensStatsAndBackReturns() {
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          keyStore = InMemoryKeyStore(bothKeys),
          historyRepository = FakeHistoryRepository(),
          sessionRepository = FakeSessionRepository(),
          settingsContent = { open ->
            Box(Modifier.fillMaxSize().testTag("screen_settings").clickable { open() })
          },
          statsContent = { Box(Modifier.fillMaxSize().testTag("screen_usage_stats")) },
        )
      }
    }
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("screen_settings").performClick()
    rule.onNodeWithTag("screen_usage_stats").assertExists()
    rule.onNodeWithTag("tab_live").assertDoesNotExist()
    rule.onNodeWithText("Thống kê").assertIsDisplayed()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("screen_settings").assertExists()
  }

  @Test
  fun incomingText_whileOnLiveTab_switchesToTranslateAndFillsInput() {
    show()
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithTag("screen_live").assertIsDisplayed()
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    rule.runOnUiThread { app.container.incomingTextBus.publish("The build is flaky on CI.", false) }
    rule.waitForIdle()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithText("The build is flaky on CI.").assertIsDisplayed()
  }

  @Test
  fun incomingText_fromSettings_returnsToTranslate() {
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          keyStore = InMemoryKeyStore(bothKeys),
          historyRepository = FakeHistoryRepository(),
          sessionRepository = FakeSessionRepository(),
          settingsContent = { _ -> Box(Modifier.fillMaxSize().testTag("screen_settings")) },
        )
      }
    }
    rule.onNodeWithTag("action_settings").performClick()
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    rule.runOnUiThread { app.container.incomingTextBus.publish("Hello there", false) }
    rule.waitForIdle()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
  }

  @Test
  fun noKeys_translateShowsGuide_andButtonOpensSettings() {
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          keyStore = InMemoryKeyStore(),
          historyRepository = FakeHistoryRepository(),
          sessionRepository = FakeSessionRepository(),
          settingsContent = { _ -> Box(Modifier.fillMaxSize().testTag("screen_settings")) },
        )
      }
    }
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule.onNodeWithText("Mở Cài đặt").assertIsDisplayed()
    rule.onNodeWithTag("screen_translate").assertDoesNotExist()
    rule.onNodeWithTag("no_key_open_settings").performClick()
    rule.onNodeWithTag("screen_settings").assertExists()
  }

  @Test
  fun openRouterOnly_translateReady_liveAsksForDeepgramOnly() {
    show(mapOf(KeyService.OPENROUTER to "sk-or-1234"))
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("screen_no_key").assertDoesNotExist()
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule.onNodeWithText("Cần API key Deepgram", substring = true).assertIsDisplayed()
    rule.onNodeWithTag("screen_live").assertDoesNotExist()
  }

  @Test
  fun topBarActions_showWithEmptyKeyStore() {
    show(keys = emptyMap())
    rule.onNodeWithTag("action_settings").assertIsDisplayed()
    rule.onNodeWithTag("action_history").assertDoesNotExist()
  }

  @Test
  fun transcript_hidesTabBar_showsBack() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.onNodeWithTag("session_item_1").performClick()
    rule.onNodeWithTag("tab_translate").assertDoesNotExist()
    rule.onNodeWithTag("action_back").assertIsDisplayed()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("tab_translate").assertIsDisplayed()
  }

  @Test
  fun translateInput_keptAfterTabSwitch() {
    show()
    rule.onNodeWithTag("translate_input").performTextInput("keep me")
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithTag("screen_live").assertIsDisplayed()
    rule.onNodeWithTag("tab_translate").performClick()
    rule.onNodeWithText("keep me").assertIsDisplayed()
  }

  @Test
  fun sessionsSearchQuery_keptAfterTabSwitch() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.onNodeWithTag("sessions_search").performTextInput("zzq")
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithText("zzq").assertIsDisplayed()
  }
}
