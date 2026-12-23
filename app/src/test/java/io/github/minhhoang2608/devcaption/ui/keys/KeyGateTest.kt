package io.github.minhhoang2608.devcaption.ui.keys

import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.data.fake.FakeKeyChecker
import io.github.minhhoang2608.devcaption.data.fake.InMemoryKeyStore
import io.github.minhhoang2608.devcaption.domain.KeyCheckResult
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyGateTest {
  @get:Rule val rule = createComposeRule()

  private val app: DevCaptionApp = ApplicationProvider.getApplicationContext()
  private val container = AppContainer(app, isE2E = true)
  private val checker = container.keyChecker as FakeKeyChecker
  private val store = InMemoryKeyStore()

  private fun show(vararg required: KeyService) =
    rule.setContent {
      DevCaptionTheme { KeyGate(required.toSet(), store, container) { Text("usable") } }
    }

  @Test
  fun noKey_asksForItHere() {
    show(KeyService.OPENROUTER)
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule.onNodeWithText("Thêm API key OpenRouter để dịch hay hơn").assertIsDisplayed()
    rule.onNodeWithText("usable").assertDoesNotExist()
  }

  @Test
  fun offlineOnly_opensTranslateWithoutAKey() {
    runBlocking { container.settingsRepository.setOfflineOnly(true) }
    show(KeyService.OPENROUTER)
    rule.onNodeWithText("usable").assertIsDisplayed()
    rule.onNodeWithTag("screen_no_key").assertDoesNotExist()
  }

  @Test
  fun offlineOnly_liveStillAsksForDeepgram() {
    runBlocking { container.settingsRepository.setOfflineOnly(true) }
    show(KeyService.OPENROUTER, KeyService.DEEPGRAM)
    rule.onNodeWithText("Thêm API key Deepgram để bắt đầu nghe").assertIsDisplayed()
    rule.onNodeWithText("usable").assertDoesNotExist()
  }

  @Test
  fun refusedKeyOrNoNetwork_showsTheError_andKeepsTheInput() {
    show(KeyService.OPENROUTER)
    rule.onNodeWithTag("key_entry_input").performScrollTo().performTextInput("sk-typed")
    for ((result, message) in
      listOf(
        KeyCheckResult.Invalid to "API key không hợp lệ",
        KeyCheckResult.NoNetwork to "Không có mạng",
        KeyCheckResult.Other("Server Error", 500) to "Lỗi 500: Server Error",
      )) {
      checker.result = result
      rule.onNodeWithTag("key_entry_save").performScrollTo().performClick()
      rule.onNodeWithTag("key_entry_error").performScrollTo().assertTextEquals(message)
      val shown =
        rule
          .onNodeWithTag("key_entry_input")
          .fetchSemanticsNode()
          .config[SemanticsProperties.EditableText]
      assertEquals("sk-typed".length, shown.length)
    }
    assertFalse(runBlocking { store.hasKey(KeyService.OPENROUTER) })
    rule.onNodeWithText("usable").assertDoesNotExist()

    // The kept text can be sent again as it is.
    checker.result = KeyCheckResult.Valid
    rule.onNodeWithTag("key_entry_save").performScrollTo().performClick()
    rule.onNodeWithText("usable").assertIsDisplayed()
    assertEquals("sk-typed", runBlocking { store.read(KeyService.OPENROUTER) })
  }

  @Test
  fun validDeepgramKey_showsTheUsableScreen() {
    show(KeyService.DEEPGRAM)
    rule.onNodeWithTag("key_entry_input").performScrollTo().performTextInput("dg-typed")
    rule.onNodeWithTag("key_entry_save").performScrollTo().performClick()
    rule.onNodeWithText("usable").assertIsDisplayed()
    rule.onNodeWithTag("screen_no_key").assertDoesNotExist()
    assertEquals("dg-typed", runBlocking { store.read(KeyService.DEEPGRAM) })
  }

  @Test
  fun sonioxPage_hasTheDecidedCopy_andNoFreeClaim() {
    show(KeyService.SONIOX)
    rule.onNodeWithText("Thêm API key Soniox để bắt đầu nghe").assertIsDisplayed()
    rule.onNodeWithText("Tạo tài khoản Soniox (trả phí, chỉ dùng dự phòng)").assertIsDisplayed()
    rule.onNodeWithText("Mở trang Soniox").assertIsDisplayed()
    rule.onNodeWithText("miễn phí", substring = true).assertDoesNotExist()
  }

  @Test
  fun sonioxPage_opensTheConsole() {
    show(KeyService.SONIOX)
    rule.onNodeWithTag("key_entry_open_page").performScrollTo().performClick()
    val intent = shadowOf(app).nextStartedActivity
    assertEquals("https://console.soniox.com/", intent.data.toString())
  }

  @Test
  fun errorSentencesAreVietnamese() {
    assertEquals("API key không hợp lệ", app.getString(R.string.key_invalid))
    assertEquals("Không có mạng", app.getString(R.string.key_no_network))
  }
}
