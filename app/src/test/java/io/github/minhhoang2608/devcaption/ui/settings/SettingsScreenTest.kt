package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.ui.nav.SettingsSubScreen
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsScreenTest {
  @get:Rule val rule = createComposeRule()
  private val fullKey = "sk-or-v1-xxxxabcd"
  private var state by mutableStateOf(SettingsUiState())

  private fun update(service: KeyService, f: (KeySectionState) -> KeySectionState) {
    state = state.copy(keys = state.keys + (service to f(state.keys.getValue(service))))
  }

  private fun show(onSave: (KeyService) -> Unit = {}, onCheck: (KeyService) -> Unit = {}) =
    rule.setContent {
      DevCaptionTheme {
        SettingsScreen(state, { s, t -> update(s) { it.copy(input = t) } }, onSave, onCheck)
      }
    }

  @Test
  fun saveKey_showsMaskedOnly() {
    show(onSave = { s -> update(s) { it.copy(input = "", masked = maskedOf(fullKey)) } })
    rule.onNodeWithTag("key_input_openrouter").performScrollTo().performTextInput(fullKey)
    rule.onNodeWithTag("key_save_openrouter").performClick()
    rule.onNodeWithTag("key_masked_openrouter").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Đã lưu: sk-…abcd").assertIsDisplayed()
    rule.onNodeWithText(fullKey).assertDoesNotExist()
  }

  private fun maskedOf(k: String) = io.github.minhhoang2608.devcaption.domain.maskKey(k)

  @Test
  fun checkButton_disabledWithoutSavedKey_enabledAfterSave_perService() {
    show()
    rule.onNodeWithTag("key_check_openrouter").assertIsNotEnabled()
    rule.onNodeWithTag("key_check_deepgram").assertIsNotEnabled()
    rule.onNodeWithText("Chưa có key", substring = false, useUnmergedTree = false)
    update(KeyService.OPENROUTER) { it.copy(masked = "sk-…abcd") }
    rule.onNodeWithTag("key_check_openrouter").assertIsEnabled()
    rule.onNodeWithTag("key_check_deepgram").assertIsNotEnabled()
  }

  @Test
  fun checkResults_renderVietnameseText() {
    update(KeyService.OPENROUTER) { it.copy(masked = "sk-…abcd", result = CheckUi.Valid) }
    update(KeyService.DEEPGRAM) { it.copy(masked = "dg-…abcd", result = CheckUi.Invalid) }
    show()
    rule.onNodeWithText("Hợp lệ").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("API key không hợp lệ").assertExists()
    update(KeyService.OPENROUTER) { it.copy(result = CheckUi.NoNetwork) }
    rule.onNodeWithText("Không có mạng").assertExists()
    update(KeyService.DEEPGRAM) { it.copy(result = CheckUi.Other(429, "rate limited")) }
    rule.onNodeWithText("Lỗi 429: rate limited").assertExists()
  }

  @Test
  fun checking_showsProgress_andDisablesButton() {
    update(KeyService.OPENROUTER) { it.copy(masked = "sk-…abcd", checking = true) }
    show()
    rule.onNodeWithTag("key_check_progress_openrouter").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("key_check_openrouter").assertIsNotEnabled()
    rule.onNodeWithTag("key_check_progress_deepgram").assertDoesNotExist()
  }

  private fun showPrefs(prefs: PrefsState, actions: PrefsActions = PrefsActions()) =
    rule.setContent {
      DevCaptionTheme {
        SettingsScreen(SettingsUiState(prefs = prefs), { _, _ -> }, {}, {}, prefsActions = actions)
      }
    }

  private fun showModels(prefs: PrefsState, actions: PrefsActions = PrefsActions()) = showScreen {
    ModelListScreen(prefs, actions)
  }

  private fun showPack(pack: PackState, actions: PrefsActions = PrefsActions()) = showScreen {
    OfflinePackScreen(pack, actions)
  }

  private fun showScreen(content: @Composable () -> Unit) =
    rule.setContent { DevCaptionTheme(content = content) }

  @Test
  fun captionSize_showsTheSampleAndANamedSliderWithItsValue() {
    showPrefs(PrefsState(captionViSp = 24, captionEnSp = 17))
    rule
      .onNodeWithText("Mình sẽ deploy bản fix lên staging chiều nay.")
      .performScrollTo()
      .assertIsDisplayed()
    rule.onNodeWithText("I'll deploy the fix to staging this afternoon.").assertExists()
    rule
      .onNodeWithTag("pref_caption_slider")
      .performScrollTo()
      .assertIsDisplayed()
      .assertContentDescriptionEquals("Cỡ chữ phụ đề")
      .assert(
        SemanticsMatcher.expectValue(
          SemanticsProperties.StateDescription,
          "Tiếng Việt: 24 sp · Tiếng Anh: 17 sp",
        )
      )
  }

  @Test
  fun dailyCap_errorAndHelper() {
    showPrefs(PrefsState(dailyCap = 500, dailyCapInput = "", dailyCapError = true))
    rule.onNodeWithTag("settings_daily_cap").performScrollTo().performClick()
    rule
      .onNodeWithTag("pref_daily_cap_error", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
    rule.onNodeWithText("Nhập một số từ 1 trở lên.").assertExists()
    // The row keeps showing the stored cap.
    rule.onNodeWithTag("settings_daily_cap").assertTextContains("500 lượt", substring = true)
  }

  @Test
  fun dailyCap_rowShowsTheCap_andOpensTheField() {
    showPrefs(PrefsState(dailyCap = 1000, dailyCapInput = "1.000"))
    val row = rule.onNodeWithTag("settings_daily_cap").performScrollTo()
    val reset = dailyResetTime(ZoneId.systemDefault())
    row.assertTextEquals("Hạn mức mỗi ngày", "1.000 lượt, đặt lại lúc $reset")
    rule.onNodeWithTag("pref_daily_cap").assertDoesNotExist()
    row.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)).performClick()
    row.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
    rule.onNodeWithText("1.000").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Tính theo ngày UTC. Hết lượt sẽ chuyển sang dịch offline.").assertExists()
    row.performScrollTo().performClick()
    rule.onNodeWithTag("pref_daily_cap").assertDoesNotExist()
  }

  @Test
  fun offlineSwitch_reflectsStoredValueAndToggles() {
    var toggled: Boolean? = null
    showPrefs(PrefsState(offlineOnly = true), PrefsActions(onOfflineOnly = { toggled = it }))
    rule.onNodeWithTag("pref_offline_only").performScrollTo().assertIsOn()
    rule.onNodeWithTag("pref_offline_only").performClick()
    assertEquals(false, toggled)
  }

  @Test
  fun models_notFoundIsSeparateNodeOutsideInputField() {
    showModels(
      PrefsState(selectedModels = listOf("a:free"), modelAddError = ModelAddError.NotFound),
      PrefsActions(),
    )
    val text = "Không tìm thấy model này trên OpenRouter."
    rule.onNodeWithTag("pref_model_error", useUnmergedTree = true).assertTextEquals(text)
    rule.onNodeWithTag("pref_model_error", useUnmergedTree = true).performScrollTo()
    rule.onNodeWithTag("pref_model_error", useUnmergedTree = true).assertIsDisplayed()
    rule.onNodeWithTag("pref_model_id_input").assertTextEquals("Thêm model theo ID", "")
  }

  @Test
  fun models_rowsMoveRemoveAndMarkers() {
    var moved: Pair<String, Boolean>? = null
    var removed: String? = null
    var added: String? = null
    showModels(
      PrefsState(
        selectedModels = listOf("a:free", "b:free"),
        catalogModels = listOf("c:free"),
        unavailable = setOf("b:free"),
        modelAddError = ModelAddError.NotFound,
      ),
      PrefsActions(
        onMoveModel = { id, up -> moved = id to up },
        onRemoveModel = { removed = it },
        onAddCatalogModel = { added = it },
      ),
    )
    rule.onNodeWithTag("pref_model_up_0").performScrollTo().assertIsNotEnabled()
    rule.onNodeWithTag("pref_model_down_1").assertIsNotEnabled()
    rule.onNodeWithTag("pref_model_unavailable_1").performScrollTo().assertIsDisplayed()
    rule
      .onNodeWithText("Không tìm thấy model này trên OpenRouter.")
      .performScrollTo()
      .assertIsDisplayed()
    rule.onNodeWithTag("pref_model_down_0").performScrollTo().performClick()
    assertEquals("a:free" to false, moved)
    rule.onNodeWithTag("pref_model_remove_1").performClick()
    assertEquals("b:free", removed)
    rule.onNodeWithTag("pref_catalog_add_0").performScrollTo().performClick()
    assertEquals("c:free", added)
  }

  @Test
  fun models_removeDisabledWhenOneLeft_addButtonSendsTypedId() {
    var adds = 0
    var typed: String? = null
    showModels(
      PrefsState(selectedModels = listOf("a:free"), modelIdInput = "x/y"),
      PrefsActions(onAddTypedModel = { adds++ }, onModelIdInput = { typed = it }),
    )
    rule.onNodeWithTag("pref_model_remove_0").performScrollTo().assertIsNotEnabled()
    rule.onNodeWithTag("pref_model_add").performScrollTo().performClick()
    assertEquals(1, adds)
    rule.onNodeWithTag("pref_model_id_input").performScrollTo().performTextInput("z")
    assertEquals(true, typed?.contains("z"))
  }

  @Test
  fun pack_notDownloaded_showsDownloadButton() {
    var downloads = 0
    showPack(PackState.NotDownloaded, PrefsActions(onDownloadPack = { downloads++ }))
    rule.onNodeWithText("Chưa tải gói dịch offline.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pack_download").performScrollTo().performClick()
    assertEquals(1, downloads)
    rule.onNodeWithText("Tải về (~30 MB, chỉ Wi‑Fi)").assertExists()
  }

  @Test
  fun pack_downloading_showsPercentAndProgressOnly() {
    showPack(PackState.Downloading(40))
    rule.onNodeWithText("Đang tải… 40%").performScrollTo().assertIsDisplayed()
    rule
      .onNodeWithTag("pack_progress")
      .assertIsDisplayed()
      .assertRangeInfoEquals(androidx.compose.ui.semantics.ProgressBarRangeInfo(0.4f, 0f..1f))
    rule.onNodeWithTag("pack_download").assertDoesNotExist()
    rule.onNodeWithTag("pack_delete").assertDoesNotExist()
  }

  @Test
  fun pack_downloaded_showsDelete() {
    var deletes = 0
    showPack(PackState.Downloaded, PrefsActions(onDeletePack = { deletes++ }))
    rule.onNodeWithText("Đã tải, dịch offline sẵn sàng.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Xoá").performScrollTo().performClick()
    assertEquals(1, deletes)
  }

  @Test
  fun pack_wifiRequiredAndFailed_offerRetry() {
    showPack(PackState.WifiRequired)
    rule.onNodeWithText("Cần kết nối Wi‑Fi để tải gói dịch.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pack_download").assertExists()
  }

  @Test
  fun pack_failed_showsMessage() {
    showPack(PackState.Failed)
    rule.onNodeWithText("Tải gói thất bại, thử lại sau.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pack_download").assertExists()
  }

  @Test
  fun linkRows_openTheirSubScreen() {
    val opened = mutableListOf<SettingsSubScreen>()
    showScreen { SettingsScreen(state, { _, _ -> }, {}, {}, onOpen = { opened += it }) }
    listOf("settings_models", "settings_pack", "settings_vision_models", "settings_stats").forEach {
      rule.onNodeWithTag(it).performScrollTo().performClick()
    }
    assertEquals(
      listOf(
        SettingsSubScreen.Models,
        SettingsSubScreen.OfflinePack,
        SettingsSubScreen.VisionModels,
        SettingsSubScreen.Stats,
      ),
      opened,
    )
  }

  private fun top(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

  @Test
  fun groupsAreInOrder_withEveryV1Setting() {
    state = state.copy(prefs = PrefsState(showLatency = true))
    show()
    val headings =
      rule
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        .fetchSemanticsNodes()
        .associate {
          it.config[SemanticsProperties.Text].joinToString { s -> s.text } to it.positionInRoot.y
        }
    val rows =
      mapOf(
        "Giao diện" to listOf("pref_theme_auto"),
        "API key" to listOf("key_input_openrouter", "key_input_deepgram", "key_input_soniox"),
        "Dịch" to
          listOf(
            "settings_models",
            "settings_daily_cap",
            "pref_offline_only",
            "settings_pack",
            "pref_vision_ai",
            "settings_vision_models",
          ),
        "Phụ đề trực tiếp" to
          listOf(
            "pref_caption_slider",
            "settings_speech_source",
            "pref_show_latency",
            "pref_copy_latency",
          ),
      )
    assertEquals(rows.keys, headings.keys)
    // The last group is one row that carries the name of the group.
    rule.onNodeWithTag("settings_stats").assertTextContains("Thống kê")
    val tops =
      rows.flatMap { (group, tags) -> listOf(headings.getValue(group)) + tags.map(::top) } +
        top("settings_stats") +
        top("settings_version")
    tops.zipWithNext().forEachIndexed { i, (a, b) -> assertTrue("item $i: $a before $b", a < b) }
  }

  @Test
  fun rows_showTheStoredValues() {
    state =
      SettingsUiState(
        prefs =
          PrefsState(
            selectedModels = listOf("a:free", "b:free"),
            visionBackupModel = "v2:free",
            pack = PackState.Downloaded,
          ),
        callsToday = 39,
      )
    show()
    fun row(tag: String) = rule.onNodeWithTag(tag)
    row("settings_models").assertTextEquals("Model dịch", "2 model, tự chuyển khi lỗi")
    row("settings_pack").assertTextEquals("Gói dịch offline", "Đã tải, sẵn sàng")
    row("settings_vision_models").assertTextEquals("Model xem ảnh", "2 model")
    row("pref_offline_only")
      .assertTextEquals("Chỉ dùng offline", "Không gửi văn bản lên OpenRouter")
    row("pref_vision_ai")
      .assertTextEquals("Dùng AI xem ảnh", "Dựng đúng bố cục, có gửi ảnh lên OpenRouter")
    row("pref_show_latency").assertTextEquals("Hiện thời gian dịch", "Ghi dưới mỗi câu phụ đề")
    row("settings_speech_source")
      .assertTextEquals("Nguồn nhận dạng giọng nói", "Tự động: Deepgram, rồi Soniox")
    row("settings_stats").assertTextEquals("Thống kê", "39 lượt hôm nay")

    state =
      state.copy(
        prefs =
          PrefsState(
            selectedModels = listOf("a:free"),
            pack = PackState.Downloading(62),
            speechSource = SpeechSource.SONIOX,
          )
      )
    row("settings_models").assertTextEquals("Model dịch", "1 model")
    row("settings_pack").assertTextEquals("Gói dịch offline", "Đang tải… 62%")
    row("settings_vision_models").assertTextEquals("Model xem ảnh", "1 model")
    row("settings_speech_source").assertTextEquals("Nguồn nhận dạng giọng nói", "Chỉ Soniox")
  }

  @Test
  fun versionLine_isAtTheBottom_andATapCopies() {
    var copies = 0
    state = state.copy(versionLine = "DevCaption 1.0.0-rc.7 (8)")
    showScreen { SettingsScreen(state, { _, _ -> }, {}, {}, onCopyVersion = { copies++ }) }
    rule
      .onNodeWithTag("settings_version")
      .performScrollTo()
      .assertIsDisplayed()
      .assertTextEquals("DevCaption 1.0.0-rc.7 (8)")
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertEquals(1, copies)
  }

  // Real font metrics, so the measured text is the one a phone would draw.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun rowsAreTouchableReadableAndUncut_atDoubleFontSize_inBothModes() {
    var dark by mutableStateOf(false)
    state =
      state.copy(prefs = PrefsState(showLatency = true), callsToday = 3, versionLine = "DevCaption")
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme(darkTheme = dark) { SettingsScreen(state, { _, _ -> }, {}, {}) }
      }
    }
    val rows =
      listOf(
        "settings_models",
        "settings_daily_cap",
        "pref_offline_only",
        "settings_pack",
        "pref_vision_ai",
        "settings_vision_models",
        "settings_speech_source",
        "pref_show_latency",
        "pref_copy_latency",
        "settings_stats",
        "settings_version",
      )
    for (isDark in listOf(false, true)) {
      dark = isDark
      rule.waitForIdle()
      val muted = (if (isDark) darkDevCaptionScheme() else lightDevCaptionScheme()).onSurfaceVariant
      for (tag in rows) {
        rule.onNodeWithTag(tag).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        val row = rule.onNodeWithTag(tag).fetchSemanticsNode()
        val rowTop = row.positionInRoot.y
        val texts =
          rule
            .onAllNodes(
              SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and
                (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))),
              useUnmergedTree = true,
            )
            .fetchSemanticsNodes()
            .map { node ->
              val out = mutableListOf<TextLayoutResult>()
              node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
              node to out.single()
            }
        assertTrue("$tag has text", texts.isNotEmpty())
        texts.forEach { (node, layout) ->
          // Not hasVisualOverflow: this action lays the text out again at the full available width,
          // so it reports an overflow for every text that is narrower than its row.
          val text = layout.multiParagraph
          assertFalse("$tag drops lines", text.didExceedMaxLines)
          assertTrue("$tag text height", text.height <= node.size.height + 1f)
          assertTrue("$tag longest word", text.minIntrinsicWidth <= node.size.width)
          val top = node.positionInRoot.y
          assertTrue("$tag starts in its row", top >= rowTop - 1f)
          assertTrue(
            "$tag ends in its row",
            top + node.size.height <= rowTop + row.size.height + 1f,
          )
        }
        // The first text is the title; the version line is muted as a whole.
        if (texts.size > 1 || tag == "settings_version")
          assertEquals("$tag colour", muted, texts.last().second.layoutInput.style.color)
      }
    }
  }

  @Test
  fun sonioxRow_showsOptionalAndNoKey_thenMaskedOnly() {
    val key = "sx-secret-1234567890wxyz"
    show(onSave = { s -> update(s) { it.copy(input = "", masked = maskedOf(key)) } })
    rule.onNodeWithTag("key_optional_soniox").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Không bắt buộc, chỉ để dự phòng").assertExists()
    rule.onNodeWithTag("key_masked_soniox").assertTextEquals("Chưa có key")
    rule.onNodeWithTag("key_input_soniox").performScrollTo().performTextInput(key)
    rule.onNodeWithTag("key_save_soniox").performClick()
    rule.onNodeWithTag("key_masked_soniox").assertTextEquals("Đã lưu: ${maskedOf(key)}")
    rule.onNodeWithText(key).assertDoesNotExist()
    rule.onAllNodes(hasText(key, substring = true)).assertCountEquals(0)
  }

  @Test
  fun saveSoniox_clearsFocusAndKeepsMaskedHintDisplayed() {
    val key = "sk-soniox-e2e-7788"
    show(onSave = { s -> update(s) { it.copy(input = "", masked = maskedOf(key)) } })
    rule.onNodeWithTag("key_input_soniox").performScrollTo().performTextInput(key)
    rule.onNodeWithTag("key_save_soniox").performClick()
    rule.onNodeWithTag("key_input_soniox").assertIsNotFocused()
    rule.onNodeWithTag("key_masked_soniox").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Đã lưu: ${maskedOf(key)}").assertIsDisplayed()
    rule.onAllNodes(hasText(key, substring = true)).assertCountEquals(0)
  }

  @Test
  fun sonioxCheck_rendersVietnameseResults() {
    update(KeyService.SONIOX) { it.copy(masked = "sx-…wxyz", result = CheckUi.Valid) }
    show()
    rule.onNodeWithTag("key_result_soniox").assertTextEquals("Hợp lệ")
    update(KeyService.SONIOX) { it.copy(result = CheckUi.Invalid) }
    rule.onNodeWithTag("key_result_soniox").assertTextEquals("API key không hợp lệ")
    update(KeyService.SONIOX) { it.copy(result = CheckUi.NoNetwork) }
    rule.onNodeWithTag("key_result_soniox").assertTextEquals("Không có mạng")
    update(KeyService.SONIOX) { it.copy(result = CheckUi.Other(500, "x")) }
    rule.onNodeWithTag("key_result_soniox").assertTextEquals("Lỗi 500: x")
  }

  @Test
  fun speechSource_freshStateAutoSelected_clickCallsAction() {
    var picked: SpeechSource? = null
    rule.setContent {
      DevCaptionTheme {
        SettingsScreen(
          SettingsUiState(),
          { _, _ -> },
          {},
          {},
          prefsActions = PrefsActions(onSpeechSource = { picked = it }),
        )
      }
    }
    rule.onNodeWithTag("pref_speech_source_auto").assertDoesNotExist()
    rule.onNodeWithTag("settings_speech_source").performScrollTo().performClick()
    rule.onNodeWithTag("pref_speech_source_auto").performScrollTo().assertIsSelected()
    rule.onNodeWithTag("pref_speech_source_deepgram").assertIsNotSelected()
    rule.onNodeWithTag("pref_speech_source_soniox").assertIsNotSelected()
    rule.onNodeWithText("Chỉ Soniox").performScrollTo().performClick()
    assertEquals(SpeechSource.SONIOX, picked)
  }

  @Test
  fun cards_haveTheDesignInset() {
    show()
    val screen = rule.onNodeWithTag("screen_settings").getUnclippedBoundsInRoot()
    val row = rule.onNodeWithTag("settings_models").getUnclippedBoundsInRoot()
    assertEquals(16.dp, row.left - screen.left)
    assertEquals(16.dp, screen.right - row.right)
  }

  @Test
  fun modelDividers_are1dpWithTheDesignInset() {
    showModels(
      PrefsState(selectedModels = listOf("a:free", "b:free"), catalogModels = listOf("c:free"))
    )
    val screen = rule.onNodeWithTag("screen_settings_models").getUnclippedBoundsInRoot()
    for (tag in listOf("pref_model_divider_0", "pref_model_divider_1", "pref_catalog_divider_0")) {
      val divider = rule.onNodeWithTag(tag, useUnmergedTree = true)
      divider.assertHeightIsEqualTo(1.dp)
      val b = divider.getUnclippedBoundsInRoot()
      assertEquals(16.dp, b.left - screen.left)
      assertEquals(16.dp, screen.right - b.right)
    }
  }

  @Test
  fun showLatencySwitch_reflectsStoredValueAndToggles() {
    var toggled: Boolean? = null
    showPrefs(PrefsState(showLatency = false), PrefsActions(onShowLatency = { toggled = it }))
    rule.onNodeWithTag("pref_show_latency").performScrollTo().assertIsOff()
    rule.onNodeWithText("Hiện thời gian dịch").assertExists()
    rule.onNodeWithTag("pref_show_latency").performClick()
    assertEquals(true, toggled)
  }

  @Test
  fun copyLatency_showsOnlyWhileTheSwitchIsOn_andCallsAction() {
    var taps = 0
    var prefs by mutableStateOf(PrefsState(showLatency = false, latencyCopiedLines = 3))
    showScreen {
      SettingsScreen(
        SettingsUiState(prefs = prefs),
        { _, _ -> },
        {},
        {},
        prefsActions = PrefsActions(onCopyLatencyLog = { taps++ }),
      )
    }
    rule.onNodeWithTag("pref_copy_latency").assertDoesNotExist()
    rule.onNodeWithTag("pref_copy_latency_result").assertDoesNotExist()
    prefs = PrefsState(showLatency = true)
    rule.onNodeWithText("Sao chép log thời gian dịch").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pref_copy_latency_result").assertDoesNotExist()
    rule.onNodeWithTag("pref_copy_latency").performClick()
    assertEquals(1, taps)
    assertTrue(top("pref_copy_latency") > top("pref_show_latency"))
    prefs = PrefsState(showLatency = false)
    rule.onNodeWithTag("pref_copy_latency").assertDoesNotExist()
  }

  @Test
  fun copyLatencyResult_saysCountOrNothingYet() {
    var prefs by mutableStateOf(PrefsState(showLatency = true, latencyCopiedLines = 12))
    rule.setContent {
      DevCaptionTheme { SettingsScreen(SettingsUiState(prefs = prefs), { _, _ -> }, {}, {}) }
    }
    rule
      .onNodeWithTag("pref_copy_latency_result")
      .performScrollTo()
      .assertTextEquals("Đã sao chép 12 dòng đo gần nhất.")
    prefs = PrefsState(showLatency = true, latencyCopiedLines = 0)
    rule
      .onNodeWithTag("pref_copy_latency_result")
      .performScrollTo()
      .assertTextEquals("Chưa có số đo nào. Hãy dùng Trực tiếp rồi bấm lại.")
  }

  @Test
  fun visionSwitch_reflectsConsentAndToggles() {
    var toggled: Boolean? = null
    showPrefs(PrefsState(visionAi = true), PrefsActions(onVisionAi = { toggled = it }))
    rule.onNodeWithTag("pref_vision_ai").performScrollTo().assertIsOn().performClick()
    assertEquals(false, toggled)
  }

  @Test
  fun visionModels_showModelsAndCatalog() {
    val calls = mutableListOf<String>()
    showScreen {
      VisionModelListScreen(
        PrefsState(
          visionModel = "v1:free",
          visionBackupModel = "v2:free",
          visionCatalog = listOf("v3:free"),
        ),
        PrefsActions(
          onVisionMoveUp = { calls += "up" },
          onVisionRemoveBackup = { calls += "remove" },
          onVisionAddCatalog = { calls += "add:$it" },
        ),
      )
    }
    rule.onNodeWithTag("pref_vision_model_0").performScrollTo().assertTextEquals("v1:free")
    rule.onNodeWithTag("pref_vision_model_1").performScrollTo().assertTextEquals("v2:free")
    rule.onNodeWithTag("pref_vision_up_1").performScrollTo().performClick()
    rule.onNodeWithTag("pref_vision_remove_1").performScrollTo().performClick()
    rule.onNodeWithTag("pref_vision_catalog_add_0").performScrollTo().performClick()
    assertEquals(listOf("up", "remove", "add:v3:free"), calls)
  }

  @Test
  fun visionSwitch_offWhenNotAllowed() {
    show()
    rule.onNodeWithTag("pref_vision_ai").performScrollTo().assertIsOff()
  }
}
