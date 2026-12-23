package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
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
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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

  @Test
  fun captionSection_showsValueLabelAndSlider() {
    showPrefs(PrefsState())
    rule.onNodeWithTag("pref_caption_slider").performScrollTo().assertIsDisplayed()
    rule
      .onNodeWithText("Tiếng Việt: 20 sp · Tiếng Anh: 14 sp")
      .performScrollTo()
      .assertIsDisplayed()
    rule.onNodeWithText("Cỡ chữ phụ đề").assertExists()
  }

  @Test
  fun dailyCap_errorAndHelper() {
    showPrefs(PrefsState(dailyCapInput = "", dailyCapError = true))
    rule
      .onNodeWithTag("pref_daily_cap_error", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
    rule.onNodeWithText("Nhập một số từ 1 trở lên.").assertExists()
  }

  @Test
  fun dailyCap_showsGroupedValueAndHelper() {
    showPrefs(PrefsState(dailyCapInput = "1.000"))
    rule.onNodeWithText("1.000").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Tính theo ngày UTC. Hết lượt sẽ chuyển sang dịch offline.").assertExists()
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
    showPrefs(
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
    showPrefs(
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
    showPrefs(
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
    showPrefs(
      PrefsState(pack = PackState.NotDownloaded),
      PrefsActions(onDownloadPack = { downloads++ }),
    )
    rule.onNodeWithText("Chưa tải gói dịch offline.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pack_download").performScrollTo().performClick()
    assertEquals(1, downloads)
    rule.onNodeWithText("Tải về (~30 MB, chỉ Wi‑Fi)").assertExists()
  }

  @Test
  fun pack_downloading_showsPercentAndProgressOnly() {
    showPrefs(PrefsState(pack = PackState.Downloading(40)))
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
    showPrefs(PrefsState(pack = PackState.Downloaded), PrefsActions(onDeletePack = { deletes++ }))
    rule.onNodeWithText("Đã tải, dịch offline sẵn sàng.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithText("Xoá").performScrollTo().performClick()
    assertEquals(1, deletes)
  }

  @Test
  fun pack_wifiRequiredAndFailed_offerRetry() {
    showPrefs(PrefsState(pack = PackState.WifiRequired))
    rule.onNodeWithText("Cần kết nối Wi‑Fi để tải gói dịch.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pack_download").assertExists()
  }

  @Test
  fun pack_failed_showsMessage() {
    showPrefs(PrefsState(pack = PackState.Failed))
    rule.onNodeWithText("Tải gói thất bại, thử lại sau.").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pack_download").assertExists()
  }

  @Test
  fun statsRowInvokesCallback() {
    var opened = 0
    rule.setContent {
      DevCaptionTheme {
        SettingsScreen(SettingsUiState(), { _, _ -> }, {}, {}, onOpenStats = { opened++ })
      }
    }
    rule.onNodeWithTag("settings_stats").performScrollTo().performClick()
    assertEquals(1, opened)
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
    rule.onNodeWithTag("pref_speech_source_auto").performScrollTo().assertIsSelected()
    rule.onNodeWithTag("pref_speech_source_deepgram").assertIsNotSelected()
    rule.onNodeWithTag("pref_speech_source_soniox").assertIsNotSelected()
    rule.onNodeWithText("Chỉ Soniox").performScrollTo().performClick()
    assertEquals(SpeechSource.SONIOX, picked)
  }

  @Test
  fun content_hasDesignInset_and1dpModelDividers() {
    showPrefs(
      PrefsState(selectedModels = listOf("a:free", "b:free"), catalogModels = listOf("c:free"))
    )
    val screen = rule.onNodeWithTag("screen_settings").getUnclippedBoundsInRoot()
    val title = rule.onNodeWithText("Giao diện").getUnclippedBoundsInRoot()
    assertEquals(12.dp, title.top - screen.top)
    assertEquals(14.dp, title.left - screen.left)
    val cap = rule.onNodeWithTag("pref_daily_cap").performScrollTo().getUnclippedBoundsInRoot()
    assertEquals(14.dp, cap.left - screen.left)
    assertEquals(14.dp, screen.right - cap.right)
    for (tag in listOf("pref_model_divider_0", "pref_model_divider_1", "pref_catalog_divider_0")) {
      val divider = rule.onNodeWithTag(tag, useUnmergedTree = true)
      divider.assertHeightIsEqualTo(1.dp)
      val b = divider.getUnclippedBoundsInRoot()
      assertEquals(14.dp, b.left - screen.left)
      assertEquals(14.dp, screen.right - b.right)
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
  fun copyLatencyButton_callsAction_andShowsResult() {
    var taps = 0
    showPrefs(PrefsState(), PrefsActions(onCopyLatencyLog = { taps++ }))
    rule.onNodeWithText("Sao chép log thời gian dịch").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pref_copy_latency_result").assertDoesNotExist()
    rule.onNodeWithTag("pref_copy_latency").performClick()
    assertEquals(1, taps)
  }

  @Test
  fun copyLatencyResult_saysCountOrNothingYet() {
    var prefs by mutableStateOf(PrefsState(latencyCopiedLines = 12))
    rule.setContent {
      DevCaptionTheme { SettingsScreen(SettingsUiState(prefs = prefs), { _, _ -> }, {}, {}) }
    }
    rule
      .onNodeWithTag("pref_copy_latency_result")
      .performScrollTo()
      .assertTextEquals("Đã sao chép 12 dòng đo gần nhất.")
    prefs = PrefsState(latencyCopiedLines = 0)
    rule
      .onNodeWithTag("pref_copy_latency_result")
      .performScrollTo()
      .assertTextEquals("Chưa có số đo nào. Hãy dùng Trực tiếp rồi bấm lại.")
  }

  @Test
  fun visionSection_showsSwitchModelsAndCatalog() {
    val calls = mutableListOf<String>()
    state =
      state.copy(
        prefs =
          state.prefs.copy(
            visionAi = true,
            visionModel = "v1:free",
            visionBackupModel = "v2:free",
            visionCatalog = listOf("v3:free"),
          )
      )
    rule.setContent {
      DevCaptionTheme {
        SettingsScreen(
          state,
          { _, _ -> },
          {},
          {},
          prefsActions =
            PrefsActions(
              onVisionAi = { calls += "ai:$it" },
              onVisionMoveUp = { calls += "up" },
              onVisionRemoveBackup = { calls += "remove" },
              onVisionAddCatalog = { calls += "add:$it" },
            ),
        )
      }
    }
    rule.onNodeWithTag("pref_vision_ai").performScrollTo().assertIsOn().performClick()
    rule.onNodeWithText("Model xem ảnh").performScrollTo().assertIsDisplayed()
    rule.onNodeWithTag("pref_vision_model_0").performScrollTo().assertTextEquals("v1:free")
    rule.onNodeWithTag("pref_vision_model_1").performScrollTo().assertTextEquals("v2:free")
    rule.onNodeWithTag("pref_vision_up_1").performScrollTo().performClick()
    rule.onNodeWithTag("pref_vision_remove_1").performScrollTo().performClick()
    rule.onNodeWithTag("pref_vision_catalog_add_0").performScrollTo().performClick()
    assertEquals(listOf("ai:false", "up", "remove", "add:v3:free"), calls)
  }

  @Test
  fun visionSwitch_offWhenNotAllowed() {
    show()
    rule.onNodeWithTag("pref_vision_ai").performScrollTo().assertIsOff()
  }
}
