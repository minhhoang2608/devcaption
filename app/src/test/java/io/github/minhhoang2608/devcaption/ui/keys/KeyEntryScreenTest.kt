package io.github.minhhoang2608.devcaption.ui.keys

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class KeyEntryScreenTest {
  @get:Rule val rule = createComposeRule()

  private var input by mutableStateOf("")
  private var saving by mutableStateOf(false)
  private var error by mutableStateOf<String?>(null)
  private var saves = 0

  private fun show(service: KeyService, fontScale: Float = 1f, dark: Boolean = false) =
    rule.setContent {
      DevCaptionTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
          KeyEntryScreen(
            service,
            input,
            onInputChange = { input = it },
            onSave = { saves++ },
            saving = saving,
            error = error,
          )
        }
      }
    }

  private fun assertCopy(title: String, service: String) {
    rule.onNodeWithTag("screen_no_key").assertIsDisplayed()
    rule
      .onNodeWithText(title)
      .performScrollTo()
      .assertIsDisplayed()
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    listOf(
        "Key được mã hoá và chỉ nằm trên điện thoại này.",
        "Tạo tài khoản $service miễn phí",
        "Mở trang tài khoản, sao chép API key rồi quay lại đây.",
        "Mở trang $service",
        "API key",
        "Lưu và kiểm tra",
      )
      .forEach { rule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
  }

  private fun assertOpens(url: String) {
    rule.onNodeWithTag("key_entry_open_page").performScrollTo().performClick()
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val started = shadowOf(app).nextStartedActivity
    assertEquals(Intent.ACTION_VIEW, started.action)
    assertEquals(Uri.parse(url), started.data)
  }

  @Test
  fun openRouter_showsItsCopy_andOpensItsPage() {
    show(KeyService.OPENROUTER)
    assertCopy("Thêm API key OpenRouter để dịch hay hơn", "OpenRouter")
    assertOpens("https://openrouter.ai/keys")
  }

  @Test
  fun deepgram_showsItsCopy_andOpensItsPage() {
    show(KeyService.DEEPGRAM, dark = true)
    assertCopy("Thêm API key Deepgram để bắt đầu nghe", "Deepgram")
    assertOpens("https://console.deepgram.com/")
  }

  @Test
  fun typedKey_isHidden_andSavedByTheButtonOrTheKeyboard() {
    show(KeyService.OPENROUTER)
    rule.onNodeWithTag("key_entry_input").performScrollTo().performTextInput("sk-test")
    assertEquals("sk-test", input)
    rule
      .onNodeWithTag("key_entry_input")
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
    rule.onNodeWithTag("key_entry_input").performImeAction()
    assertEquals(1, saves)
    rule.onNodeWithTag("key_entry_save").performScrollTo().performClick()
    assertEquals(2, saves)
  }

  @Test
  fun error_isUnderTheField_andTheInputStays() {
    input = "sk-test"
    show(KeyService.DEEPGRAM)
    rule.onNodeWithTag("key_entry_error").assertDoesNotExist()
    error = "API key không hợp lệ"
    val message = rule.onNodeWithTag("key_entry_error").assertTextEquals("API key không hợp lệ")
    message.performScrollTo().assertIsDisplayed()
    message.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    val field =
      rule
        .onNodeWithTag("key_entry_input")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "API key không hợp lệ"))
        .fetchSemanticsNode()
    assertTrue(message.fetchSemanticsNode().boundsInRoot.top >= field.boundsInRoot.bottom)
    assertEquals("sk-test", input)
  }

  @Test
  fun whileSaving_theButtonIsOff_andProgressShows() {
    input = "sk-test"
    show(KeyService.OPENROUTER)
    rule.onNodeWithTag("key_entry_save").assertIsEnabled()
    rule.onNodeWithTag("key_entry_progress", useUnmergedTree = true).assertDoesNotExist()
    saving = true
    rule.onNodeWithTag("key_entry_save").assertIsNotEnabled()
    rule.onNodeWithTag("key_entry_progress", useUnmergedTree = true).assertExists()
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun bigFont_keepsAllText_andTouchTargetsAreLargeEnough() {
    error = "Không có mạng"
    show(KeyService.OPENROUTER, fontScale = 2f)
    rule.onNodeWithContentDescription("API key").assertExists()
    listOf(
        "Thêm API key OpenRouter để dịch hay hơn",
        "Key được mã hoá và chỉ nằm trên điện thoại này.",
        "Mở trang OpenRouter",
        "Không có mạng",
        "Lưu và kiểm tra",
      )
      .forEach { text ->
        val layouts = mutableListOf<TextLayoutResult>()
        rule
          .onNodeWithText(text, useUnmergedTree = true)
          .performScrollTo()
          .assertIsDisplayed()
          .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse("$text lost lines", layout.multiParagraph.didExceedMaxLines)
        assertTrue("$text is cut", layout.multiParagraph.height <= layout.size.height + 1f)
      }
    val min = with(Density(1f)) { 48.dp.toPx() } - 0.5f
    listOf("key_entry_open_page", "key_entry_input", "key_entry_save").forEach {
      val touch = rule.onNodeWithTag(it).performScrollTo().fetchSemanticsNode().touchBoundsInRoot
      assertTrue("$it is $touch", touch.height >= min && touch.width >= min)
    }
  }
}
