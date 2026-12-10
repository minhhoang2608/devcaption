package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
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
    rule.onNodeWithTag("key_input_openrouter").performTextInput(fullKey)
    rule.onNodeWithTag("key_save_openrouter").performClick()
    rule.onNodeWithTag("key_masked_openrouter").assertIsDisplayed()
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
    rule.onNodeWithText("Hợp lệ").assertIsDisplayed()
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
    rule.onNodeWithTag("key_check_progress_openrouter").assertIsDisplayed()
    rule.onNodeWithTag("key_check_openrouter").assertIsNotEnabled()
    rule.onNodeWithTag("key_check_progress_deepgram").assertDoesNotExist()
  }
}
