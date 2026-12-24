package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
// The sheet is clipped to a path: without native graphics every touch in it misses.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlossaryEditorSheetTest {
  @get:Rule val rule = createComposeRule()

  private val events = mutableListOf<GlossaryEvent>()

  /** Records the events and applies the typed text, as the ViewModel does. */
  private fun show(initial: EditorState, dark: Boolean = false) {
    var editor by mutableStateOf(initial)
    val onEvent = { event: GlossaryEvent ->
      events += event
      editor =
        when (event) {
          is GlossaryEvent.TermChanged -> editor.copy(term = event.value)
          is GlossaryEvent.TranslationChanged -> editor.copy(translation = event.value)
          is GlossaryEvent.NoteChanged -> editor.copy(note = event.value)
          is GlossaryEvent.KeepEnglishChanged -> editor.copy(keepEnglish = event.value)
          else -> editor
        }
    }
    rule.setContent { DevCaptionTheme(darkTheme = dark) { GlossaryEditorSheet(editor, onEvent) } }
    rule.waitForIdle()
  }

  private fun bounds(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

  /** Opens a keyboard of [heightDp] over the sheet's window; returns where its top edge is. */
  private fun openKeyboard(heightDp: Int): Float {
    val root = rule.onNodeWithTag("editor_save").fetchSemanticsNode().root
    val view = (root as ViewRootForTest).view
    val density = rule.density.density
    val insets =
      WindowInsetsCompat.Builder()
        .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (heightDp * density).toInt()))
        .setVisible(WindowInsetsCompat.Type.ime(), true)
        .build()
    rule.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(view, insets) }
    // The sheet polls the root inset on a handler; let the looper reach those polls.
    repeat(4) {
      rule.runOnUiThread {
        org.robolectric.shadows.ShadowLooper.idleMainLooper(
          100,
          java.util.concurrent.TimeUnit.MILLISECONDS,
        )
      }
      rule.waitForIdle()
    }
    return view.height / density - heightDp
  }

  @Test
  fun editSheetEndsWithDeleteInAlertColour() {
    show(EditorState(id = 7, term = "deploy"))
    rule.onNodeWithTag("editor_delete").assertIsDisplayed().assertTextContains("Xoá thuật ngữ")
    assertTrue(bounds("editor_delete").top >= bounds("editor_save").bottom)
    val alert = io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors().alert
    val image = rule.onNodeWithTag("editor_delete").captureToImage()
    val pixel = image.toPixelMap()[4, image.height / 2]
    assertEquals(alert, pixel)
    rule.onNodeWithTag("editor_delete").performClick()
    assertEquals(listOf<GlossaryEvent>(GlossaryEvent.DeleteEditing), events)
  }

  @Test
  fun addSheetHasNoDeleteButton() {
    show(EditorState())
    rule.onAllNodes(hasTestTag("editor_delete")).assertCountEquals(0)
  }

  @Test
  fun newEntry_showsEveryFieldWithItsHint() {
    show(EditorState())
    rule.onNodeWithText("Thêm thuật ngữ").assertIsDisplayed()
    rule
      .onNodeWithTag("editor_term")
      .assertIsDisplayed()
      .assertTextContains("Thuật ngữ")
      .assertTextContains("vd. feature flag")
    rule
      .onNodeWithTag("editor_translation")
      .assertIsDisplayed()
      .assertTextContains("Nghĩa")
      .assertTextContains("vd. cờ bật tắt tính năng")
    rule
      .onNodeWithTag("editor_note")
      .assertIsDisplayed()
      .assertTextContains("Ghi chú")
      .assertTextContains("Không bắt buộc")
    rule
      .onNodeWithTag("editor_keep_en")
      .assertTextEquals("Giữ EN", "feature flag")
      .assertHeightIsAtLeast(48.dp)
      .assertIsSelected()
    rule
      .onNodeWithTag("editor_translate_vi")
      .assertTextEquals("Dịch VI", "cờ bật tắt")
      .assertHeightIsAtLeast(48.dp)
      .assertIsNotSelected()
    rule
      .onNodeWithTag("editor_save")
      .assertIsDisplayed()
      .assertTextEquals("Lưu")
      .assertHeightIsAtLeast(48.dp)
  }

  @Test
  fun storedEntry_showsItsValues() {
    show(EditorState(4, "requirement", "yêu cầu", keepEnglish = false, note = "tài liệu"))
    rule.onNodeWithText("Sửa thuật ngữ").assertIsDisplayed()
    rule.onNodeWithTag("editor_term").assertTextContains("requirement")
    rule.onNodeWithTag("editor_translation").assertTextContains("yêu cầu")
    rule.onNodeWithTag("editor_note").assertTextContains("tài liệu")
    rule.onNodeWithTag("editor_translate_vi").assertIsSelected()
  }

  @Test
  fun fieldsAndButtons_sendEvents() {
    show(EditorState())
    rule.onNodeWithTag("editor_term").performTextInput("foobar")
    rule.onNodeWithTag("editor_translation").performTextInput("mẫu")
    rule.onNodeWithTag("editor_translate_vi").performClick().assertIsSelected()
    rule.onNodeWithTag("editor_note").performTextInput("thử")
    rule.onNodeWithTag("editor_save").performClick()
    assertEquals(
      listOf(
        GlossaryEvent.TermChanged("foobar"),
        GlossaryEvent.TranslationChanged("mẫu"),
        GlossaryEvent.KeepEnglishChanged(false),
        GlossaryEvent.NoteChanged("thử"),
        GlossaryEvent.Save,
      ),
      events,
    )
  }

  @Test
  fun error_isShownAndFocusesTheTerm() {
    show(EditorState(error = EditorError.EMPTY_TERM))
    rule.onNodeWithText("Thuật ngữ không được để trống").assertIsDisplayed()
    rule.onNodeWithTag("editor_term").assertIsFocused()
    rule.onNodeWithTag("editor_save").performClick()
    assertEquals(GlossaryEvent.Save, events.last())
  }

  @Test
  fun keyboard_coversNeitherTheFocusedFieldNorSave() {
    show(EditorState())
    rule.onNodeWithTag("editor_note").performScrollTo().performClick()
    rule.onNodeWithTag("editor_note").assertIsFocused()
    val keyboardTop = openKeyboard(heightDp = 280)
    val note = bounds("editor_note")
    val save = bounds("editor_save")
    rule.onNodeWithTag("editor_note").assertIsDisplayed()
    assertTrue("$note $save", note.top.value >= 0f && note.bottom <= save.top)
    assertTrue("$save $keyboardTop", save.bottom.value <= keyboardTop)
    // The first field is reachable as well, and "Lưu" stays in place.
    rule.onNodeWithTag("editor_term").performScrollTo().performClick().assertIsFocused()
    assertEquals(save, bounds("editor_save"))
    rule.onNodeWithTag("editor_save").performClick()
    assertEquals(GlossaryEvent.Save, events.last())
  }

  @Test
  // The window of the sheet ignores an overridden LocalDensity, so the scale is set here.
  @Config(fontScale = 2f)
  fun largeFont_dark_everythingIsReachable() {
    show(EditorState(), dark = true)
    rule.onNodeWithTag("editor_save").assertIsDisplayed()
    listOf(
        "editor_note",
        "editor_translate_vi",
        "editor_keep_en",
        "editor_translation",
        "editor_term",
      )
      .forEach { rule.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
    // The two choices are below each other, so their text has the whole width.
    assertTrue(bounds("editor_keep_en").bottom <= bounds("editor_translate_vi").top)
  }
}
