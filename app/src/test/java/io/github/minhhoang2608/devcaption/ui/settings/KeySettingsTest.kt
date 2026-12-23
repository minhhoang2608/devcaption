package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStatus
import io.github.minhhoang2608.devcaption.domain.maskKey
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeySettingsTest {
  @get:Rule val rule = createComposeRule()
  private val fullKey = "sk-or-v1-xxxxabcd"
  private var state by mutableStateOf(SettingsUiState())
  private var dark by mutableStateOf(false)
  private val saved = mutableListOf<KeyService>()
  private val checked = mutableListOf<KeyService>()
  private val closed = mutableListOf<KeyService>()

  private fun update(service: KeyService, f: (KeySectionState) -> KeySectionState) {
    state = state.copy(keys = state.keys + (service to f(state.keys.getValue(service))))
  }

  // A dialog window takes its font size from the device, so the sheet test draws the content
  // itself.
  private fun showSheetContent(service: KeyService, fontScale: Float) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          KeySheetContent(service, state.keys.getValue(service), {}, onSave = {}, onCheck = {})
        }
      }
    }

  private fun show(fontScale: Float = 1f) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          SettingsScreen(
            state,
            { s, t -> update(s) { it.copy(input = t) } },
            onSave = { s ->
              saved += s
              update(s) {
                it.copy(input = "", masked = maskKey(it.input), status = KeyStatus.UNCHECKED)
              }
            },
            onCheck = { checked += it },
            onKeySheetClosed = { s ->
              closed += s
              update(s) { it.copy(input = "", result = null) }
            },
          )
        }
      }
    }

  private fun openSheet(service: String) =
    rule.onNodeWithTag("key_row_$service").performScrollTo().performClick()

  /** Clicks through semantics, because a tap may miss the window of the sheet in Robolectric. */
  private fun press(tag: String) {
    rule.onNodeWithTag(tag).assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
    rule.waitForIdle()
  }

  private fun showSavedKeys() {
    update(KeyService.OPENROUTER) { it.copy(masked = "sk-…4f2a", status = KeyStatus.VALID) }
    update(KeyService.DEEPGRAM) { it.copy(masked = "dg-…91bc", status = KeyStatus.INVALID) }
    update(KeyService.SONIOX) { it.copy(status = KeyStatus.MISSING) }
  }

  @Test
  fun rows_showTheShortenedKeyAndTheStoredLabel() {
    showSavedKeys()
    show()
    fun row(service: String) = rule.onNodeWithTag("key_row_$service")
    row("openrouter").assertTextEquals("OpenRouter", "sk-…4f2a", "Hợp lệ").assertHasClickAction()
    row("deepgram").assertTextEquals("Deepgram", "dg-…91bc", "Không hợp lệ")
    row("soniox").assertTextEquals("Soniox", "Không bắt buộc, chỉ để dự phòng", "Chưa có")
    update(KeyService.DEEPGRAM) { KeySectionState(status = KeyStatus.MISSING) }
    update(KeyService.SONIOX) { it.copy(masked = "sx-…wxyz", status = KeyStatus.UNCHECKED) }
    row("deepgram").assertTextEquals("Deepgram", "Chưa có")
    row("soniox").assertTextEquals("Soniox", "sx-…wxyz", "Chưa kiểm tra")
    // The field is only in the sheet, and nothing was checked to show the labels.
    rule.onNodeWithTag("key_input_openrouter").assertDoesNotExist()
    assertTrue(checked.isEmpty())
  }

  @Test
  fun row_hasNoLabelUntilTheStatusIsLoaded() {
    show()
    rule.onNodeWithTag("key_row_openrouter").assertTextEquals("OpenRouter")
    rule.onNodeWithTag("key_status_openrouter", useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun save_closesTheSheet_andReopeningShowsOnlyTheShortenedKey() {
    update(KeyService.OPENROUTER) { it.copy(status = KeyStatus.MISSING) }
    show()
    openSheet("openrouter")
    rule.onNodeWithTag("key_sheet_saved_openrouter").assertTextEquals("Chưa có key")
    rule.onNodeWithTag("key_save_openrouter").assertIsNotEnabled()
    rule.onNodeWithTag("key_input_openrouter").performTextInput(fullKey)
    assertEquals(fullKey, state.keys.getValue(KeyService.OPENROUTER).input)
    val shown =
      rule
        .onNodeWithTag("key_input_openrouter")
        .fetchSemanticsNode()
        .config[SemanticsProperties.EditableText]
    assertFalse("the typed key is hidden", shown.text.contains(fullKey))
    press("key_save_openrouter")
    assertEquals(listOf(KeyService.OPENROUTER), saved)
    assertEquals(listOf(KeyService.OPENROUTER), closed)
    rule.onNodeWithTag("key_sheet").assertDoesNotExist()
    rule
      .onNodeWithTag("key_row_openrouter")
      .assertTextEquals("OpenRouter", "sk-…abcd", "Chưa kiểm tra")

    openSheet("openrouter")
    rule.onNodeWithTag("key_sheet_saved_openrouter").assertTextEquals("Đã lưu: sk-…abcd")
    rule.onNodeWithText("Dán key vào đây", useUnmergedTree = true).assertExists()
    rule.onAllNodes(hasText(fullKey, substring = true)).assertCountEquals(0)
  }

  @Test
  fun checkButton_needsASavedKeyAndAnEmptyField() {
    show()
    openSheet("deepgram")
    rule.onNodeWithTag("key_check_deepgram").assertIsNotEnabled()
    update(KeyService.DEEPGRAM) { it.copy(masked = "dg-…abcd", status = KeyStatus.UNCHECKED) }
    press("key_check_deepgram")
    assertEquals(listOf(KeyService.DEEPGRAM), checked)
    // The sheet stays open to show the answer.
    update(KeyService.DEEPGRAM) { it.copy(status = KeyStatus.VALID, result = CheckUi.Valid) }
    rule.onNodeWithTag("key_sheet_status_deepgram").assertTextEquals("Hợp lệ")
    update(KeyService.DEEPGRAM) { it.copy(input = "dg-new") }
    rule.onNodeWithTag("key_check_deepgram").assertIsNotEnabled()
    rule.onNodeWithTag("key_save_deepgram").assertIsEnabled()
  }

  @Test
  fun checking_showsProgress_andDisablesTheButton() {
    update(KeyService.OPENROUTER) { it.copy(masked = "sk-…abcd") }
    show()
    openSheet("openrouter")
    rule.onNodeWithTag("key_check_openrouter").assertIsEnabled()
    update(KeyService.OPENROUTER) { it.copy(checking = true) }
    rule.onNodeWithTag("key_check_progress_openrouter", useUnmergedTree = true).assertIsDisplayed()
    rule.onNodeWithTag("key_check_openrouter").assertIsNotEnabled()
  }

  @Test
  fun checkResults_showTheErrorInTheSheet_forEveryService() {
    show()
    for (service in SETTINGS_KEY_SERVICES) {
      val tag = service.name.lowercase()
      update(service) { it.copy(masked = "xy-…wxyz", status = KeyStatus.UNCHECKED) }
      openSheet(tag)
      val cases =
        mapOf(
          CheckUi.Invalid to "API key không hợp lệ",
          CheckUi.NoNetwork to "Không có mạng",
          CheckUi.Other(429, "rate limited") to "Lỗi 429: rate limited",
          CheckUi.Other(null, "timeout") to "Lỗi: timeout",
        )
      cases.forEach { (result, text) ->
        update(service) { it.copy(result = result) }
        rule.onNodeWithTag("key_result_$tag").assertTextEquals(text)
      }
      update(service) { it.copy(result = CheckUi.Valid, status = KeyStatus.VALID) }
      rule.onNodeWithTag("key_result_$tag").assertDoesNotExist()
      rule.onNodeWithTag("key_sheet_status_$tag").assertTextEquals("Hợp lệ")
      dismissSheet()
    }
    assertEquals(SETTINGS_KEY_SERVICES, closed)
  }

  private fun dismissSheet() {
    rule
      .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
      .onFirst()
      .performSemanticsAction(SemanticsActions.Dismiss)
    rule.waitForIdle()
    rule.onNodeWithTag("key_sheet").assertDoesNotExist()
  }

  @Test
  fun dismissingTheSheet_savesNothing_andForgetsTheTypedKey() {
    show()
    openSheet("soniox")
    rule.onNodeWithTag("key_input_soniox").performTextInput(fullKey)
    dismissSheet()
    assertTrue(saved.isEmpty())
    assertEquals(listOf(KeyService.SONIOX), closed)
    assertEquals("", state.keys.getValue(KeyService.SONIOX).input)
  }

  @Test
  @Config(sdk = [34], qualifiers = "w400dp-h800dp")
  fun keyboard_movesTheFieldAndTheButtonsUp() {
    show()
    openSheet("openrouter")
    fun bottom(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot().bottom
    val tags = listOf("key_input_openrouter", "key_save_openrouter")
    val before = tags.map(::bottom)
    val keyboard = 300
    rule.runOnUiThread {
      ViewCompat.dispatchApplyWindowInsets(
        ShadowDialog.getLatestDialog().window!!.decorView,
        WindowInsetsCompat.Builder()
          .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))
          .setVisible(WindowInsetsCompat.Type.ime(), true)
          .build(),
      )
    }
    rule.waitForIdle()
    tags.zip(before).forEach { (tag, was) ->
      assertTrue("$tag is above the keyboard", bottom(tag) <= was - (keyboard - 1).dp)
      rule.onNodeWithTag(tag).assertIsDisplayed()
    }
  }

  /** The texts in [tag], or [tag] itself, with their layouts. */
  private fun texts(tag: String): List<Pair<SemanticsNode, TextLayoutResult>> =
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

  private fun assertReadable(tag: String) {
    val box = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
    val boxTop = box.positionInRoot.y
    val texts = texts(tag)
    assertTrue("$tag has text", texts.isNotEmpty())
    texts.forEach { (node, layout) ->
      // Not hasVisualOverflow: this action lays the text out again at the full available width, so
      // it reports an overflow for every text that is narrower than its row.
      val text = layout.multiParagraph
      assertFalse("$tag drops lines", text.didExceedMaxLines)
      assertTrue("$tag text height", text.height <= node.size.height + 1f)
      assertTrue("$tag longest word", text.minIntrinsicWidth <= node.size.width)
      val top = node.positionInRoot.y
      assertTrue("$tag text starts inside", top >= boxTop - 1f)
      assertTrue("$tag text ends inside", top + node.size.height <= boxTop + box.size.height + 1f)
    }
  }

  // Real font metrics, so the measured text is the one a phone would draw.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun rows_areTouchableReadableAndColoured_atDoubleFontSize_inBothModes() {
    showSavedKeys()
    show(fontScale = 2f)
    for (isDark in listOf(false, true)) {
      dark = isDark
      rule.waitForIdle()
      val colors = if (isDark) darkDevCaptionColors() else lightDevCaptionColors()
      val scheme = if (isDark) darkDevCaptionScheme() else lightDevCaptionScheme()
      for (tag in listOf("key_row_openrouter", "key_row_deepgram", "key_row_soniox")) {
        rule.onNodeWithTag(tag).assertHeightIsAtLeast(48.dp)
        assertReadable(tag)
      }
      fun labelColour() = texts("key_status_openrouter").single().second.layoutInput.style.color
      val expected =
        mapOf(
          KeyStatus.VALID to colors.onSuccess,
          KeyStatus.MISSING to colors.onWarning,
          KeyStatus.INVALID to colors.onAlert,
          KeyStatus.UNCHECKED to scheme.onSurfaceVariant,
        )
      expected.forEach { (status, colour) ->
        update(KeyService.OPENROUTER) { it.copy(status = status) }
        rule.waitForIdle()
        assertEquals("$status", colour, labelColour())
        assertReadable("key_row_openrouter")
      }
    }
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun sheet_isTouchableNamedAndReadable_atDoubleFontSize_inBothModes() {
    showSavedKeys()
    showSheetContent(KeyService.DEEPGRAM, fontScale = 2f)
    for (isDark in listOf(false, true)) {
      dark = isDark
      rule.waitForIdle()
      for (tag in listOf("key_check_deepgram", "key_save_deepgram", "key_input_deepgram")) rule
        .onNodeWithTag(tag)
        .assertHeightIsAtLeast(48.dp)
      for (tag in
        listOf(
          "key_sheet_saved_deepgram",
          "key_sheet_status_deepgram",
          "key_check_deepgram",
          "key_save_deepgram",
        )) assertReadable(tag)
    }
    rule.onNodeWithTag("key_input_deepgram").assertContentDescriptionEquals("Key mới")
    rule
      .onNodeWithTag("key_input_deepgram")
      .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
  }
}
