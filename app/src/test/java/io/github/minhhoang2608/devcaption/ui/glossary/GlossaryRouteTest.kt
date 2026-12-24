package io.github.minhhoang2608.devcaption.ui.glossary

import android.os.Looper
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = DevCaptionApp::class)
// Rows and sheets are clipped to a path: without native graphics every touch on them misses.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlossaryRouteTest {
  @get:Rule val rule = createComposeRule()

  /** The app container uses Room outside E2E; this test needs the seeded Fake glossary. */
  @Before
  fun useFakeGlossary() {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    DevCaptionApp::class.java.getDeclaredField("container").apply {
      isAccessible = true
      set(app, AppContainer(app, isE2E = true))
    }
  }

  /** Lets the 300 ms search debounce run out. */
  private fun settle() {
    rule.waitForIdle()
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
    rule.waitForIdle()
  }

  private fun search(text: String) {
    rule.onNodeWithTag("glossary_search").performTextReplacement(text)
    settle()
  }

  private fun filter(name: String) {
    rule.onNodeWithTag("glossary_filter_$name").performClick()
    settle()
  }

  private fun row(term: String) = rule.onNode(hasText(term) and hasClickAction())

  @Test
  fun field_showsCountOf150_andFiltersCombineWithSearch() {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val repository = app.container.glossaryRepository
    runBlocking {
      repository.add(GlossaryEntry(0, "API gateway", "cổng API", keepEnglish = true))
      repository.add(GlossaryEntry(0, "api key", "khoá API", keepEnglish = false))
      repeat(150 - repository.all().size) {
        repository.add(GlossaryEntry(0, "term $it", "từ $it", keepEnglish = true))
      }
    }
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    settle()
    rule.onNodeWithText("Tìm trong 150 thuật ngữ").assertIsDisplayed()
    search("api")
    row("API gateway").assertIsDisplayed()
    row("api key").assertIsDisplayed()
    filter("keep_en")
    row("API gateway").assertIsDisplayed()
    row("api key").assertDoesNotExist()
    rule.onNodeWithText("term 0").assertDoesNotExist()
    filter("translate_vi")
    row("API gateway").assertDoesNotExist()
    row("api key").assertIsDisplayed()
    filter("all")
    row("API gateway").assertIsDisplayed()
    row("api key").assertIsDisplayed()
    // N is the whole glossary, not the matches.
    search("")
    rule.onNodeWithTag("glossary_search").assertContentDescriptionEquals("Tìm trong 150 thuật ngữ")
  }

  @Test
  fun searchWithoutMatch_opensTheEditorWithTheTerm() {
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    search("foobar")
    rule.onNodeWithText("Không tìm thấy thuật ngữ").assertIsDisplayed()
    rule.onNodeWithText("Thêm “foobar”").assertIsDisplayed().performClick()
    settle()
    rule.onNodeWithTag("editor_term").assertTextContains("foobar")
  }

  @Test
  fun prefilledTerm_isSavedWithTheChosenKind() {
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    search("foobar")
    rule.onNodeWithTag("glossary_add_query").performClick()
    settle()
    rule.onNodeWithTag("editor_translate_vi").performScrollTo().performClick()
    rule.onNodeWithTag("editor_translate_vi").assertIsSelected()
    rule.onNodeWithTag("editor_save").assertIsDisplayed().performClick()
    settle()
    rule.onNodeWithTag("editor_save").assertDoesNotExist()
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val saved =
      runBlocking { app.container.glossaryRepository.all() }.single { it.term == "foobar" }
    assertEquals(false, saved.keepEnglish)
    rule.onNodeWithTag("glossary_row_${saved.id}").assertIsDisplayed()
  }

  @Test
  fun entryTap_opensTheEditorWithItsValues() {
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    settle()
    row("backlog").performClick()
    settle()
    rule.onNodeWithText("Sửa thuật ngữ").assertIsDisplayed()
    rule.onNodeWithTag("editor_term").assertTextContains("backlog")
    rule.onNodeWithTag("editor_translation").assertTextContains("danh sách tồn đọng")
  }

  private fun rowCount() = rule.onAllNodes(hasTestTag("glossary_row_3")).fetchSemanticsNodes().size

  private fun deleteBacklog() {
    rule.onNodeWithTag("glossary_row_3").performTouchInput { swipeLeft() }
    rule.mainClock.advanceTimeBy(500)
    rule.waitForIdle()
  }

  @Test
  fun deleteThenUndo_bringsRowBack() {
    rule.mainClock.autoAdvance = false
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    rule.mainClock.advanceTimeBy(500)
    assertEquals(1, rowCount())
    deleteBacklog()
    assertEquals(0, rowCount())
    rule.onNodeWithText("Hoàn tác").performClick()
    rule.mainClock.advanceTimeBy(2_000)
    rule.waitForIdle()
    org.robolectric.shadows.ShadowLooper.idleMainLooper()
    rule.mainClock.advanceTimeBy(500)
    rule.waitForIdle()
    rule.mainClock.autoAdvance = true
    rule.waitForIdle()
    rule.waitUntil(5_000) { rowCount() == 1 }
    assertEquals(1, rowCount())
  }

  @Test
  fun expiredUndo_isNotShownAfterComingBack() {
    val shown = androidx.compose.runtime.mutableStateOf(true)
    rule.setContent { DevCaptionTheme { if (shown.value) GlossaryRoute() } }
    settle()
    deleteBacklog()
    rule.onNodeWithText("Hoàn tác").assertIsDisplayed()
    shown.value = false
    settle()
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(6_000))
    rule.waitForIdle()
    shown.value = true
    settle()
    rule.onNodeWithText("Hoàn tác").assertDoesNotExist()
  }

  @Test
  fun deleteWithoutUndo_staysDeleted() {
    rule.mainClock.autoAdvance = false
    rule.setContent { DevCaptionTheme { GlossaryRoute() } }
    rule.mainClock.advanceTimeBy(500)
    deleteBacklog()
    rule.mainClock.advanceTimeBy(10_000)
    rule.waitForIdle()
    assertEquals(0, rowCount())
  }
}
