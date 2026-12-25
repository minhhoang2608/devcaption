package io.github.minhhoang2608.devcaption.ui.nav

import android.Manifest
import android.content.ClipboardManager
import android.os.Looper
import androidx.activity.ComponentDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeReadinessChecker
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.ReadinessInput
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.ui.a11y.scrollClearOfBars
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import java.time.Duration
import java.util.concurrent.TimeUnit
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
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper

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
    shadowOf(app())
      .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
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
  fun textSizeSheet_changesTheSettingsValue_andTheSessionGoesOn() {
    useFakeContainer()
    shadowOf(app())
      .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    val live = app().container.liveSessionController
    show()
    rule.onNodeWithTag("tab_live").performClick()
    try {
      rule.runOnUiThread { live.start() }
      rule.waitForTag("live_text_size")
      rule.onNodeWithTag("live_text_size").performClick()
      rule.waitForTag("live_text_size_sheet")
      rule.onNodeWithTag("screen_settings").assertDoesNotExist()
      rule.onNodeWithTag("live_text_size_slider").performSemanticsAction(
        SemanticsActions.SetProgress
      ) {
        it(28f)
      }
      rule.waitForText("Tiếng Việt 28 sp, tiếng Anh 20 sp")
      val stored = runBlocking { app().container.settingsRepository.settings.first() }
      assertEquals(28, stored.captionSizeViSp)
      assertEquals(ListenState.Listening, live.state.value)
      rule.runOnUiThread {
        (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
      }
      rule.waitForIdle()
      rule.onNodeWithTag("live_text_size_sheet").assertDoesNotExist()
      // Cài đặt shows the same value.
      rule.onNodeWithTag("live_minimise").performClick()
      rule.waitForTag("action_settings")
      rule.onNodeWithTag("action_settings").performClick()
      rule.waitUntil(5_000) {
        rule
          .onAllNodes(
            hasTestTag("pref_caption_slider") and
              SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                "Tiếng Việt: 28 sp · Tiếng Anh: 20 sp",
              )
          )
          .fetchSemanticsNodes()
          .isNotEmpty()
      }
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
      .also { rule.scrollClearOfBars(it) }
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
    shadowOf(app())
      .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    show()
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("live_continue")
    val live = app().container.liveSessionController
    try {
      rule
        .onNodeWithTag("live_continue")
        .performScrollTo()
        .also { rule.scrollClearOfBars(it) }
        .performClick()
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
    shadowOf(app())
      .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    show(sessions = container.sessionRepository)
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("live_continue")
    val live = container.liveSessionController
    try {
      rule
        .onNodeWithTag("live_continue")
        .performScrollTo()
        .also { rule.scrollClearOfBars(it) }
        .performClick()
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
      .assertHasClickAction()
      .assertTextEquals("OpenRouter")
    rule.onNodeWithTag("top_chip_glossary").assertDoesNotExist()
  }

  @Test
  fun glossaryTab_showsCountInSearchField_notInTopBar() {
    show()
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.waitForIdle()
    rule
      .onNodeWithTag("glossary_search")
      .assertIsDisplayed()
      .assertContentDescriptionContains("Tìm trong", substring = true)
    rule.onNodeWithTag("top_chip_glossary").assertDoesNotExist()
    rule.onNodeWithTag("top_chip_translate").assertDoesNotExist()
  }

  @Test
  // The sheet is clipped to a path: without native graphics every touch in it misses.
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun glossaryMenu_opensTheCsvSheetWithTheRealCount() {
    useFakeContainer(extraTerms = 1)
    show()
    rule.onNodeWithContentDescription("Nhập hoặc xuất CSV").assertDoesNotExist()
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.onNodeWithText("Bảng thuật ngữ").assertDoesNotExist()
    rule
      .onNodeWithContentDescription("Nhập hoặc xuất CSV")
      .assertIsDisplayed()
      .assertTouchHeightIsEqualTo(48.dp)
      .assertTouchWidthIsEqualTo(48.dp)
      .performClick()
    rule.onNodeWithText("Bảng thuật ngữ").assertIsDisplayed()
    rule.onNodeWithText("Nhập CSV").assertIsDisplayed()
    rule.onNodeWithTag("glossary_export").assertTextEquals("Xuất CSV", "7 thuật ngữ")
    // Picking an action closes the sheet.
    rule.onNodeWithTag("glossary_import").performClick()
    rule.onNodeWithText("Bảng thuật ngữ").assertDoesNotExist()
  }

  @Test
  fun tappingEachTab_showsItsScreen() {
    show()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("screen_live")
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
            Box(
              Modifier.fillMaxSize().testTag("screen_settings").clickable {
                open(SettingsSubScreen.Stats)
              }
            )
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

  private fun openSettings(savedKeys: Boolean = true) {
    useFakeContainer(savedKeys = savedKeys)
    show()
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("screen_settings").assertIsDisplayed()
  }

  @Test
  fun settingsRows_openTheirScreens_andBackReturns() {
    openSettings()
    listOf(
        Triple("settings_models", "screen_settings_models", "Model dịch"),
        Triple("settings_pack", "screen_settings_pack", "Gói dịch offline"),
        Triple("settings_vision_models", "screen_settings_vision_models", "Model xem ảnh"),
        Triple("settings_stats", "screen_usage_stats", "Thống kê"),
      )
      .forEach { (row, screen, title) ->
        rule.onNodeWithTag(row).performScrollTo().performClick()
        rule.onNodeWithTag(screen).assertIsDisplayed()
        rule.onNodeWithTag("top_bar_title").assertTextEquals(title)
        assertBackAndNoTabBar()
        rule.onNodeWithTag("action_back").performClick()
        rule.onNodeWithTag("screen_settings").assertIsDisplayed()
      }
  }

  @Test
  fun keyRow_savesThenChecksInItsSheet_andOpeningSettingsChecksNothing() {
    openSettings(savedKeys = false)
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val checker = app.container.keyChecker as FakeKeyChecker
    val key = "sk-or-v1-secret-7788"
    fun row() = rule.onNodeWithTag("key_row_openrouter").performScrollTo()
    fun press(tag: String) {
      rule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
      rule.waitForIdle()
    }

    row().assertTextEquals("OpenRouter", "Chưa có").performClick()
    rule.onNodeWithTag("key_input_openrouter").performTextInput(key)
    press("key_save_openrouter")
    rule.onNodeWithTag("key_sheet").assertDoesNotExist()
    row().assertTextEquals("OpenRouter", "sk-…7788", "Chưa kiểm tra")
    assertEquals(key, runBlocking { app.container.keyStore.read(KeyService.OPENROUTER) })
    assertEquals(emptyList<KeyService>(), checker.checked)

    row().performClick()
    rule.onNodeWithTag("key_sheet_saved_openrouter").assertTextEquals("Đã lưu: sk-…7788")
    press("key_check_openrouter")
    assertEquals(listOf(KeyService.OPENROUTER), checker.checked)
    rule.onNodeWithTag("key_sheet_status_openrouter").assertTextEquals("Hợp lệ")
    row().assertTextEquals("OpenRouter", "sk-…7788", "Hợp lệ")
    rule.onAllNodes(hasText(key, substring = true)).assertCountEquals(0)
  }

  @Test
  fun settingsAndItsSubScreens_startBelowTheTopBar() {
    useFakeContainer()
    show(windowInsets = WindowInsets(top = 24.dp))
    rule.onNodeWithTag("action_settings").performClick()
    fun assertStartsBelowTopBar(screen: String) {
      rule.waitForIdle()
      val bar = rule.onNodeWithTag("top_bar").fetchSemanticsNode().boundsInRoot
      assertTrue("top bar has a height", bar.height > 0f)
      // Position, not clipped bounds: the exact edge the content is laid out at.
      assertEquals(screen, bar.bottom, topOf(screen), 0.5f)
    }
    assertStartsBelowTopBar("screen_settings")
    listOf(
        "settings_models" to "screen_settings_models",
        "settings_pack" to "screen_settings_pack",
        "settings_vision_models" to "screen_settings_vision_models",
        "settings_stats" to "screen_usage_stats",
      )
      .forEach { (row, screen) ->
        rule.onNodeWithTag(row).performScrollTo().performClick()
        assertStartsBelowTopBar(screen)
        rule.onNodeWithTag("action_back").performClick()
      }
  }

  @Test
  fun modelAddedInTheSubScreen_isCountedInSettings() {
    openSettings()
    rule.onNodeWithTag("settings_models").performScrollTo().assertTextContains("1 model")
    rule.onNodeWithTag("settings_models").performClick()
    rule.onNodeWithTag("model_add_open").performScrollTo().performClick()
    rule.waitForTag("pref_catalog_add_0")
    // Through semantics: a tap may miss the window of the sheet in Robolectric.
    rule
      .onNodeWithTag("pref_catalog_add_0")
      .performScrollTo()
      .performSemanticsAction(SemanticsActions.OnClick)
    rule.waitForTag("pref_model_1")
    rule.onNodeWithTag("model_sheet").assertDoesNotExist()
    rule.onNodeWithTag("action_back").performClick()
    rule
      .onNodeWithTag("settings_models")
      .performScrollTo()
      .assertTextContains("2 model, tự chuyển khi lỗi")
  }

  @Test
  fun visionModels_haveTheirOwnListAndMenu() {
    openSettings()
    rule.onNodeWithTag("settings_vision_models").performScrollTo().performClick()
    val main = AppSettings.DEFAULT_VISION_MODEL
    val backup = AppSettings.DEFAULT_VISION_BACKUP_MODEL
    rule.onNodeWithTag("pref_vision_model_0").assertTextEquals("1", main, "Đang dùng")
    rule.onNodeWithTag("pref_vision_model_1").assertTextEquals("2", backup, "Dự phòng")
    rule.onNodeWithTag("pref_vision_model_menu_0").performScrollTo().performClick()
    rule.onNodeWithTag("pref_vision_model_remove_0").performClick()
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("pref_vision_model_1").fetchSemanticsNodes().isEmpty()
    }
    rule.onNodeWithTag("pref_vision_model_0").assertTextEquals("1", backup, "Đang dùng")
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("settings_vision_models").performScrollTo().assertTextContains("1 model")
    rule.onNodeWithTag("settings_models").performScrollTo().assertTextContains("1 model")
  }

  @Test
  fun packDownload_goesOnAfterLeavingItsScreen() {
    openSettings()
    rule.onNodeWithTag("settings_pack").performScrollTo().performClick()
    rule.onNodeWithTag("pack_download").performClick()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("screen_settings").assertIsDisplayed()
    // Runs the delays of the Fake download on the main looper.
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
    rule.waitForIdle()
    rule.onNodeWithTag("settings_pack").performScrollTo().assertTextContains("Đã tải, sẵn sàng")
  }

  @Test
  fun settingsBottom_showsUsageAndVersion_andATapCopiesTheVersion() {
    openSettings()
    rule.onNodeWithTag("settings_stats").performScrollTo().assertTextContains("3 lượt hôm nay")
    val line = "DevCaption 1.0.0-rc.7 (8) · 5cbc5f9"
    rule.onNodeWithTag("settings_version").performScrollTo().assertTextEquals(line).performClick()
    rule.onNodeWithText("Đã sao chép").assertIsDisplayed()
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val clip = app.getSystemService(ClipboardManager::class.java).primaryClip
    assertEquals(line, clip?.getItemAt(0)?.text?.toString())
  }

  @Test
  fun repeatedVersionTaps_doNotQueueSnackbars() {
    openSettings()
    rule.onNodeWithTag("settings_version").performScrollTo()
    // The action itself: a touch would hit the snackbar, which covers the line once it shows.
    repeat(3) {
      rule.onNodeWithTag("settings_version").performSemanticsAction(SemanticsActions.OnClick)
    }
    rule.onNodeWithText("Đã sao chép").assertIsDisplayed()
    // One short snackbar takes 4 s; three queued ones would take 12 s.
    rule.mainClock.advanceTimeBy(6_000)
    rule.onNodeWithText("Đã sao chép").assertDoesNotExist()
  }

  @Test
  fun incomingText_whileOnLiveTab_switchesToTranslateAndFillsInput() {
    show()
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("screen_live")
    rule.onNodeWithTag("screen_live").assertIsDisplayed()
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    rule.runOnUiThread { app.container.incomingTextBus.publish("The build is flaky on CI.", false) }
    rule.waitForIdle()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithText("The build is flaky on CI.").assertIsDisplayed()
  }

  @Test
  fun incomingText_whileOnHistory_switchesEvenWhenTranslateConsumesFirst() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.waitForIdle()
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val bus = app.container.incomingTextBus
    // Whoever takes the text first (the Translate ViewModel) must not hide it from the shell.
    rule.runOnUiThread {
      bus.publish("Run it again.", false)
      bus.pending.value?.let { bus.consume(it.id) }
    }
    rule.waitForIdle()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
  }

  @Test
  fun incomingText_whileOnGlossary_switchesEvenWhenTranslateConsumesFirst() {
    show()
    rule.onNodeWithTag("tab_glossary").performClick()
    rule.waitForTag("screen_glossary")
    val bus = app().container.incomingTextBus
    rule.runOnUiThread {
      bus.publish("Run it again.", false)
      bus.pending.value?.let { bus.consume(it.id) }
    }
    rule.waitForIdle()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_translate").assertIsSelected()
  }

  @Test
  fun incomingText_withPreset_fromHistory_showsPresetWithoutTranslatingAgain() {
    useFakeContainer()
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.waitForTag("screen_history")
    val preset = TranslateResult("bản dịch có sẵn", TranslationSource.MLKIT)
    rule.runOnUiThread { app().container.incomingTextBus.publish("Hello preset", true, preset) }
    rule.waitForTag("screen_translate")
    rule.onNodeWithTag("translate_input").assertTextEquals("Hello preset")
    rule.onNodeWithTag("translate_result").assertTextEquals("bản dịch có sẵn")
    // The fake engine would answer "[VI] Hello preset" if it had been called.
    rule.onNodeWithText("[VI] Hello preset").assertDoesNotExist()
  }

  @Test
  fun incomingText_whileMinimisedSession_switchesAndKeepsListening() {
    useFakeContainer()
    shadowOf(app()).grantPermissions(Manifest.permission.RECORD_AUDIO)
    val live = app().container.liveSessionController
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.waitForTag("screen_history")
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("live_idle")
    try {
      rule.runOnUiThread { live.start() }
      rule.waitForTag("live_control_bar")
      rule.onNodeWithTag("live_minimise").performClick()
      rule.waitForTag("listening_bar")
      rule.onNodeWithTag("screen_history").assertIsDisplayed()
      rule.runOnUiThread { app().container.incomingTextBus.publish("The build is flaky.", false) }
      rule.waitForTag("screen_translate")
      rule.onNodeWithTag("screen_translate").assertIsDisplayed()
      rule.onNodeWithTag("listening_bar").assertIsDisplayed()
      assertEquals(ListenState.Listening, live.state.value)
    } finally {
      rule.runOnUiThread { live.stop() }
    }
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
  fun noKeys_translateAsksForTheKey_andSettingsStayReachable() {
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
    // The gate reads the offline settings from storage before it asks for a key.
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("screen_no_key").fetchSemanticsNodes().isNotEmpty()
    }
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule.onNodeWithText("Thêm API key OpenRouter để dịch hay hơn").assertIsDisplayed()
    rule.onNodeWithTag("screen_translate").assertDoesNotExist()
    rule.onNodeWithTag("action_settings").performClick()
    rule.onNodeWithTag("screen_settings").assertExists()
  }

  @Test
  fun openRouterOnly_translateReady_liveAsksForDeepgramOnly() {
    show(mapOf(KeyService.OPENROUTER to "sk-or-1234"))
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("screen_no_key").assertDoesNotExist()
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule.onNodeWithText("Thêm API key Deepgram để bắt đầu nghe").assertIsDisplayed()
    rule.onNodeWithTag("screen_live").assertDoesNotExist()
  }

  @Test
  fun deepgramOnly_liveOpens() {
    show(mapOf(KeyService.DEEPGRAM to "dg-key-1234"))
    rule.onNodeWithTag("tab_live").performClick()
    rule.waitForTag("screen_live")
    rule.onNodeWithTag("screen_live").assertIsDisplayed()
    rule.onNodeWithTag("screen_no_key").assertDoesNotExist()
  }

  @Test
  fun keysTypedOnTheTabs_openBothScreens() {
    useFakeContainer()
    show(emptyMap())
    rule.onNodeWithTag("key_entry_input").performScrollTo().performTextInput("sk-typed")
    rule.onNodeWithTag("key_entry_save").performScrollTo().performClick()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_live").performClick()
    rule.onNodeWithText("Thêm API key Deepgram để bắt đầu nghe").assertIsDisplayed()
    rule.onNodeWithTag("key_entry_input").performScrollTo().performTextInput("dg-typed")
    rule.onNodeWithTag("key_entry_save").performScrollTo().performClick()
    rule.waitForTag("screen_live")
    rule.onNodeWithTag("screen_live").assertIsDisplayed()
  }

  @Test
  fun topBarActions_showWithEmptyKeyStore() {
    show(keys = emptyMap())
    rule.onNodeWithTag("action_settings").assertIsDisplayed()
    rule.onNodeWithTag("action_history").assertDoesNotExist()
  }

  @Test
  fun sessionRenamedInItsTranscript_showsTheNameThereAndInTheList() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.onNodeWithTag("session_item_1").performClick()
    rule.waitForTag("transcript_segment_1")
    rule.onNodeWithTag("transcript_rename").performClick()
    rule.onNodeWithTag("session_rename_field").performTextReplacement("Demo E2E")
    rule.onNodeWithTag("session_rename_save").performScrollTo().performClick()
    rule.onNodeWithTag("session_rename_field").assertDoesNotExist()
    rule.onNodeWithTag("transcript_title").assertTextEquals("Demo E2E")
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("session_title_1", useUnmergedTree = true).assertTextEquals("Demo E2E")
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
            Box(
              Modifier.fillMaxSize().testTag("screen_settings").clickable {
                open(SettingsSubScreen.Stats)
              }
            )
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
  @Config(qualifiers = "w400dp-h800dp")
  fun imageResult_putsSourceAndSwapInTheTopBar_untilTheScreenCloses() {
    useFakeContainer()
    show()
    rule.onNodeWithTag("translate_pick_image").performScrollTo().performClick()
    rule.waitForTag("image_consent_deny")
    rule.onNodeWithTag("image_swap").assertDoesNotExist()
    rule.onNodeWithTag("image_consent_deny").performClick()
    waitForImageResult()
    val inTopBar = hasAnyAncestor(hasTestTag("top_bar"))
    rule.onNode(hasTestTag("image_source") and inTopBar).assertTextEquals("OpenRouter · free")
    rule.onNode(hasTestTag("image_swap") and inTopBar).assertIsDisplayed().performClick()
    waitForImageResult()
    rule.onNodeWithTag("action_back").performClick()
    rule.onNodeWithTag("image_swap").assertDoesNotExist()
    rule.onNodeWithTag("image_source").assertDoesNotExist()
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
    rule.waitForTag("screen_live")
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

  // Native: legacy graphics can't tell whether a tap is inside the rounded end of the card.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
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
    // Dịch clears the input focus, so focus the control at the end like a keyboard user would.
    rule.onNodeWithTag("translate_keep_terms").performSemanticsAction(SemanticsActions.RequestFocus)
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
  fun historyRow_opensInTranslateWithoutEngineCall_andHistoryKeepsItsSearch() {
    useFakeContainer()
    val saved =
      HistoryItem(
        id = 1,
        source = "We will roll out later.",
        result = "bản dịch đã lưu",
        direction = Direction.EN_VI,
        engine = "OpenRouter · free",
        createdAt = 1,
      )
    show(history = FakeHistoryRepository(listOf(saved)))
    rule.onNodeWithTag("translate_input").performTextInput("typed before")
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_search").performTextInput("ban dich")
    rule.waitForTag("history_item_1")
    rule.onNodeWithTag("history_item_1").performScrollTo().performClick()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_translate").assertIsSelected()
    rule.onNodeWithTag("translate_input").assertTextEquals("We will roll out later.")
    // A new translation would give the fake engine's text and be saved in the app's own history.
    rule.onNodeWithTag("translate_result").assertTextEquals("bản dịch đã lưu")
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    assertTrue(
      runBlocking { app.container.historyRepository.observe("", favoritesOnly = false).first() }
        .isEmpty()
    )
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_search").assertTextContains("ban dich")
  }

  @Test
  fun emptyTranslations_buttonOpensTranslate() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.waitForTag("history_empty")
    rule
      .onNodeWithTag("history_empty_action")
      .performScrollTo()
      .assertTextEquals("Dịch thử một câu")
      .performClick()
    rule.onNodeWithTag("screen_translate").assertIsDisplayed()
    rule.onNodeWithTag("tab_translate").assertIsSelected()
    // Back in Lịch sử, not a second Dịch on top of it.
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_empty").assertIsDisplayed()
  }

  @Test
  fun emptySessions_buttonOpensLiveWithoutListening() {
    useFakeContainer()
    // Nothing but the app itself could stop it from listening.
    shadowOf(app())
      .grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    show(sessions = FakeSessionRepository.empty())
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.waitForTag("sessions_empty")
    rule
      .onNodeWithTag("sessions_empty_action")
      .performScrollTo()
      .assertTextEquals("Bắt đầu nghe")
      .performClick()
    rule.waitForTag("live_idle")
    rule.onNodeWithTag("tab_live").assertIsSelected()
    assertEquals(ListenState.Idle, app().container.liveSessionController.state.value)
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
  private fun useFakeContainer(extraTerms: Int = 0, savedKeys: Boolean = true) {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    app.container = AppContainer(app, isE2E = true)
    runBlocking {
      // The session controller reads its own key store: without a key it stops listening at once.
      if (savedKeys) app.container.prefillE2eKeys()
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

  /** The fake translator waits on the main looper, whose clock only moves when a test moves it. */
  private fun waitForImageResult() =
    rule.waitUntil(5_000) {
      ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
      rule.onAllNodesWithTag("image_result_card").fetchSemanticsNodes().isNotEmpty()
    }

  private fun ComposeContentTestRule.waitForText(text: String) =
    waitUntil(5_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

  private fun ComposeContentTestRule.waitForTag(tag: String) =
    waitUntil(5_000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
}
