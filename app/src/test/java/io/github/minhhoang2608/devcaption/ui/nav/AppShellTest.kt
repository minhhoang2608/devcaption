package io.github.minhhoang2608.devcaption.ui.nav

import android.Manifest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeReadinessChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.ReadinessInput
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppShellTest {
  @get:Rule val rule = createComposeRule()

  private val bothKeys =
    mapOf(KeyService.OPENROUTER to "sk-or-1234", KeyService.DEEPGRAM to "dg-key-1234")

  private fun show(
    keys: Map<KeyService, String> = bothKeys,
    windowInsets: WindowInsets = WindowInsets(0.dp),
    history: FakeHistoryRepository = FakeHistoryRepository(),
    sessions: SessionRepository = FakeSessionRepository(),
  ) =
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          windowInsets = windowInsets,
          keyStore = InMemoryKeyStore(keys),
          historyRepository = history,
          sessionRepository = sessions,
          liveSessionController = app().container.liveSessionController,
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
  fun listening_hidesTheTabBar_andShowsTimerSourceAndCallsLeft() {
    useFakeContainer()
    shadowOf(app()).grantPermissions(Manifest.permission.RECORD_AUDIO)
    val live = app().container.liveSessionController
    val tabs = listOf("tab_translate", "tab_live", "tab_history", "tab_glossary")
    val topItems = listOf("live_timer", "live_engine_label", "live_llm_remaining")
    show()
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("live_idle")
    // The screen before listening has only its title and Cài đặt.
    topItems.forEach { rule.onNodeWithTag(it).assertDoesNotExist() }
    tabs.forEach { rule.onNodeWithTag(it).assertIsDisplayed() }
    try {
      rule.runOnUiThread { live.start() }
      rule.waitForTag("live_llm_remaining")
      topItems.forEach { rule.onNodeWithTag(it).assertIsDisplayed() }
      rule.onNodeWithTag("live_control_bar").assertIsDisplayed()
      (tabs + "top_bar").forEach { rule.onNodeWithTag(it).assertDoesNotExist() }
      // Other tabs keep the tab bar while the session goes on.
      rule.runOnUiThread { app().container.incomingTextBus.publish("The build is flaky.", false) }
      rule.waitForTag("screen_translate")
      tabs.forEach { rule.onNodeWithTag(it).assertIsDisplayed() }
      topItems.forEach { rule.onNodeWithTag(it).assertDoesNotExist() }
      assertEquals(ListenState.Listening, live.state.value)
      rule.onNodeWithTag("tab_live").performClick()
      rule.waitForTag("live_control_bar")
      tabs.forEach { rule.onNodeWithTag(it).assertDoesNotExist() }
    } finally {
      rule.runOnUiThread { live.stop() }
    }
    rule.waitForTag("live_idle")
    tabs.forEach { rule.onNodeWithTag(it).assertIsDisplayed() }
  }

  @Test
  fun textSizeButton_opensSettings_andTheSessionGoesOn() {
    useFakeContainer()
    shadowOf(app()).grantPermissions(Manifest.permission.RECORD_AUDIO)
    val live = app().container.liveSessionController
    show()
    rule.onNodeWithTag("tab_live").performClick()
    try {
      rule.runOnUiThread { live.start() }
      rule.waitForTag("live_text_size")
      rule.onNodeWithTag("live_text_size").performClick()
      rule.waitForTag("screen_settings")
      assertEquals(ListenState.Listening, live.state.value)
      rule.onNodeWithTag("action_back").performClick()
      rule.waitForTag("live_control_bar")
    } finally {
      rule.runOnUiThread { live.stop() }
    }
  }

  @Test
  fun missingKeyRow_opensSettings_backReturnsToLive() {
    useFakeContainer()
    (app().container.readinessChecker as FakeReadinessChecker).input =
      ReadinessInput(
        speechSource = SpeechSource.SONIOX,
        savedKeys = setOf(KeyService.OPENROUTER, KeyService.DEEPGRAM),
      )
    show()
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("live_ready_speech")
    rule
      .onNodeWithTag("live_ready_speech")
      .performScrollTo()
      .assertTextContains("Soniox")
      .assertTextContains("Chưa có key")
      .performClick()
    rule.onNodeWithTag("screen_settings").assertExists()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("live_idle").assertIsDisplayed()
  }

  @Test
  fun continueButton_continuesTheLatestSession() {
    useFakeContainer()
    shadowOf(app()).grantPermissions(Manifest.permission.RECORD_AUDIO)
    show()
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("live_continue")
    val live = app().container.liveSessionController
    try {
      rule.onNodeWithTag("live_continue").performScrollTo().performClick()
      assertEquals(1L, live.continuedSessionId.value)
      assertEquals(ListenState.Listening, live.state.value)
    } finally {
      live.stop()
    }
  }

  // Legacy graphics can't tell whether a tap is inside the rounded sheet.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun stoppedSession_isNamedInTheSheet_andOpensItsTranscript() {
    useFakeContainer()
    val container = app().container
    container.sessionRecordingObserver.start()
    shadowOf(app()).grantPermissions(Manifest.permission.RECORD_AUDIO)
    show(sessions = container.sessionRepository)
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("live_continue")
    val live = container.liveSessionController
    try {
      rule.onNodeWithTag("live_continue").performScrollTo().performClick()
      // The stored 25 minutes are loaded and one more second has passed.
      rule.waitUntil(10_000) { live.elapsedSeconds.value > 1500 }
      rule.onNodeWithTag("live_start_stop").performClick()
      rule.waitForTag("live_saved_sheet")
      rule.onNodeWithTag("live_saved_name").performTextInput("Họp API")
      rule.onNodeWithTag("live_saved_open").performScrollTo().performClick()
      rule.waitForTag("screen_transcript")
      rule.onNodeWithTag("live_saved_sheet").assertDoesNotExist()
      rule.waitUntil(5_000) {
        runBlocking { container.sessionRepository.session(1).first() }?.summary?.title == "Họp API"
      }
      rule.onNodeWithTag("action_back").performClick()
      rule.waitForTag("live_idle")
      rule.onNodeWithTag("live_saved_sheet").assertDoesNotExist()
    } finally {
      live.stop()
    }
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
  fun settings_and_stats_showBack_noTabBar() {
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
    rule.onNodeWithTag("screen_settings").assertIsDisplayed()
    assertBackAndNoTabBar()
    rule.onNodeWithTag("screen_settings").performClick()
    rule.onNodeWithTag("screen_usage_stats").assertIsDisplayed()
    assertBackAndNoTabBar()
  }

  @Test
  fun image_showsBack_noTabBar_andBackKeepsInput() {
    useFakeContainer()
    show()
    rule.onNodeWithTag("translate_input").performTextInput("keep me")
    rule.onNodeWithTag("translate_pick_image").performScrollTo().performClick()
    rule.waitForTag("image_consent_deny")
    rule.onNodeWithTag("image_consent_deny").performClick()
    rule.waitForTag("screen_image")
    assertBackAndNoTabBar()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("tab_translate").assertIsDisplayed()
    rule.onNodeWithTag("translate_input").assertTextContains("keep me")
  }

  @Test
  fun translateInputAndResult_keptAfterTabSwitch() {
    useFakeContainer()
    show()
    rule.onNodeWithTag("translate_input").performTextInput("The deployment failed on staging.")
    rule.onNodeWithTag("translate_button").performScrollTo().performClick()
    rule.waitForTag("translate_result")
    rule
      .onNodeWithTag("translate_result")
      .assertTextContains("Triển khai thất bại trên staging.", substring = true)
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithTag("screen_live").assertIsDisplayed()
    rule.onNodeWithTag("translate_result").assertDoesNotExist()
    rule.onNodeWithTag("tab_translate").performClick()
    rule
      .onNodeWithTag("translate_input")
      .assertTextContains("The deployment failed on staging.", substring = true)
    rule
      .onNodeWithTag("translate_result")
      .assertTextContains("Triển khai thất bại trên staging.", substring = true)
  }

  @Test
  fun scrolledGlossary_openSettings_back_keepsTabAndScroll() {
    useFakeContainer(extraTerms = 60)
    show()
    rule.onNodeWithTag("tab_glossary").performClick()
    val before = scrollTo("glossary_list", "glossary_row_")
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("glossary_list").assertDoesNotExist()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("screen_glossary").assertIsDisplayed()
    rule.onNodeWithTag("tab_glossary").assertIsDisplayed()
    assertEquals(before, visibleRows("glossary_row_"))
  }

  @Test
  fun glossaryScroll_keptAfterTabSwitch() {
    useFakeContainer(extraTerms = 60)
    show()
    rule.onNodeWithTag("tab_glossary").performClick()
    val before = scrollTo("glossary_list", "glossary_row_")
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("glossary_list").assertDoesNotExist()
    rule.onNodeWithTag("tab_glossary").performClick()
    assertEquals(before, visibleRows("glossary_row_"))
  }

  @Test
  fun scrolledHistory_openTranscript_back_keepsScroll() {
    show(sessions = manySessions())
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    val before = scrollTo("sessions_list", "session_item_")
    rule.onNodeWithTag(before.keys.elementAt(1)).performClick()
    rule.onNodeWithTag("screen_transcript").assertIsDisplayed()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("screen_history").assertIsDisplayed()
    assertEquals(before, visibleRows("session_item_"))
  }

  @Test
  fun scrolledTranslations_openSettings_back_keepsQueryAndScroll() {
    val items =
      (1L..60L).map {
        HistoryItem(
          id = it,
          source = "keep $it",
          result = "giữ $it",
          direction = Direction.EN_VI,
          engine = "OpenRouter",
          createdAt = it,
        )
      }
    show(history = FakeHistoryRepository(items))
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_search").performTextInput("keep")
    val before = scrollTo("history_list", "history_item_")
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("history_list").assertDoesNotExist()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("history_search").assertTextContains("keep")
    assertEquals(before, visibleRows("history_item_"))
  }

  // At the end of a list there is nothing left to scroll, so a taller screen would move the rows.
  @Test
  fun lastGlossaryRow_openSettings_back_staysInPlace() {
    useFakeContainer(extraTerms = 60)
    show()
    rule.onNodeWithTag("tab_glossary").performClick()
    val before = scrollTo("glossary_list", "glossary_row_", index = 65)
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("glossary_list").assertDoesNotExist()
    rule.onNodeWithTag("action_back").performClick()
    assertEquals(before, visibleRows("glossary_row_"))
  }

  @Test
  fun lastSession_openTranscript_back_staysInPlace() {
    show(sessions = manySessions())
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    val before = scrollTo("sessions_list", "session_item_", index = 59)
    rule.onNodeWithTag(before.keys.last()).performClick()
    rule.onNodeWithTag("screen_transcript").assertIsDisplayed()
    rule.onNodeWithTag("action_back").performClick()
    assertEquals(before, visibleRows("session_item_"))
  }

  @Test
  fun translateScrolledToTheEnd_openSettings_back_staysInPlace() {
    useFakeContainer()
    show()
    rule.onNodeWithTag("translate_input").performTextInput("The deployment failed on staging.")
    rule.onNodeWithTag("translate_button").performScrollTo().performClick()
    rule.waitForTag("translate_keep_terms")
    val start = topOf("translate_input")
    rule.onNodeWithTag("translate_keep_terms").performScrollTo()
    rule.waitForIdle()
    val before = topOf("translate_input")
    assertTrue("Dịch did not scroll", before < start)
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("translate_input").assertDoesNotExist()
    // Checked while the screen fades in. Without a touch screen (the mode of this test) Compose
    // then
    // focuses the first control and scrolls to it, which is not what is tested here.
    rule.mainClock.autoAdvance = false
    rule.onNodeWithTag("action_back").performClick()
    repeat(6) { rule.mainClock.advanceTimeByFrame() }
    assertEquals(before, topOf("translate_input"), 0.5f)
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

  private fun app() = ApplicationProvider.getApplicationContext<DevCaptionApp>()

  /** Every engine and repository of the app is a Fake: no network, no seeding in the background. */
  private fun useFakeContainer(extraTerms: Int = 0) {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    app.container = AppContainer(app, isE2E = true)
    runBlocking {
      // The session controller reads its own key store: without a key it stops listening at once.
      app.container.prefillE2eKeys()
      repeat(extraTerms) {
        app.container.glossaryRepository.add(GlossaryEntry(0, "term %02d".format(it), "từ $it"))
      }
    }
  }

  private fun manySessions(): FakeSessionRepository {
    val start = FakeSessionRepository.FIXTURE_START_MILLIS
    val sessions =
      (1L..60L).map { FakeSessionRepository.Stored(it, "Họp $it", start + it * 60_000, 600) }
    return FakeSessionRepository(FakeSessionRepository.Data(sessions, emptyList()))
  }

  private fun assertBackAndNoTabBar() {
    rule.onNodeWithTag("action_back").assertIsDisplayed()
    listOf("tab_translate", "tab_live", "tab_history", "tab_glossary").forEach {
      rule.onNodeWithTag(it).assertDoesNotExist()
    }
  }

  /** Scrolls [list] to item [index] and returns the rows on screen with their positions. */
  private fun scrollTo(list: String, rowPrefix: String, index: Int = 30): Map<String, Float> {
    rule.waitForTag(list)
    rule.waitUntil(5_000) { visibleRows(rowPrefix).isNotEmpty() }
    val top = visibleRows(rowPrefix)
    rule.onNodeWithTag(list).performScrollToIndex(index)
    rule.waitForIdle()
    val scrolled = visibleRows(rowPrefix)
    assertTrue("the list did not scroll", top.keys.first() !in scrolled)
    return scrolled
  }

  private fun topOf(tag: String): Float =
    rule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

  private fun visibleRows(prefix: String): Map<String, Float> =
    rule
      .onAllNodes(
        SemanticsMatcher("test tag starts with $prefix") {
          it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
        }
      )
      .fetchSemanticsNodes()
      .associate { it.config[SemanticsProperties.TestTag] to it.boundsInRoot.top }

  private fun ComposeContentTestRule.waitForTag(tag: String) =
    waitUntil(5_000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
}
