package io.github.minhhoang2608.devcaption.ui.nav

import android.Manifest
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The last row of every tab list can be scrolled above the floating bars (#595), in light and dark
 * and at normal and doubled font scale.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class TabListInsetTest(private val dark: Boolean, private val fontScale: Float) {
  companion object {
    @JvmStatic
    @Parameters(name = "dark={0}, fontScale={1}")
    fun configs(): List<Array<Any>> =
      listOf(false, true).flatMap { d -> listOf(1f, 2f).map { f -> arrayOf<Any>(d, f) } }

    private const val COUNT = 30
  }

  @get:Rule val rule = createComposeRule()

  private fun app() = ApplicationProvider.getApplicationContext<DevCaptionApp>()

  private fun show() {
    val app = app()
    app.container = AppContainer(app, isE2E = true)
    runBlocking {
      app.container.prefillE2eKeys()
      repeat(COUNT) {
        app.container.glossaryRepository.add(GlossaryEntry(0, "term %02d".format(it), "từ $it"))
      }
    }
    shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
    val history =
      FakeHistoryRepository(
        (1L..COUNT).map {
          HistoryItem(
            id = it,
            source = "source $it",
            result = "kết quả $it",
            direction = Direction.EN_VI,
            engine = "fake",
            createdAt = it * 1000,
          )
        }
      )
    val start = FakeSessionRepository.FIXTURE_START_MILLIS
    val sessions =
      FakeSessionRepository(
        FakeSessionRepository.Data(
          (1L..COUNT).map { FakeSessionRepository.Stored(it, "Họp $it", start + it * 60_000, 600) },
          emptyList(),
        )
      )
    rule.setContent {
      val density = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
        DevCaptionTheme(darkTheme = dark) {
          DevCaptionAppShell(
            windowInsets = WindowInsets(0.dp),
            historyRepository = history,
            sessionRepository = sessions,
            liveSessionController = app.container.liveSessionController,
          )
        }
      }
    }
  }

  private fun top(tag: String): Float =
    rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top

  private fun bottom(tag: String): Float =
    rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.bottom

  private fun waitForTag(tag: String) =
    rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

  private fun scrollToEnd(list: String) {
    waitForTag(list)
    val lazy = rule.onNodeWithTag(list).fetchSemanticsNode().config
    lazy.getOrNull(SemanticsActions.ScrollToIndex)?.let {
      rule.onNodeWithTag(list).performScrollToIndex(COUNT - 1)
    }
    scrollBy(rule.onNodeWithTag(list).fetchSemanticsNode())
  }

  private fun scrollBy(node: SemanticsNode) {
    val scrollable = scrollableIn(node) ?: return
    rule
      .onNode(SemanticsMatcher("id = ${scrollable.id}") { it.id == scrollable.id })
      .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_000_000f) }
    rule.waitForIdle()
  }

  private fun scrollableIn(node: SemanticsNode): SemanticsNode? =
    if (SemanticsActions.ScrollBy in node.config) node
    else node.children.firstNotNullOfOrNull { scrollableIn(it) }

  private fun lowestBottomIn(node: SemanticsNode): Float =
    (node.children.map { lowestBottomIn(it) } +
        node.boundsInRoot.bottom.takeIf { node.children.isEmpty() })
      .filterNotNull()
      .maxOrNull() ?: 0f

  private fun assertAbove(what: String, bottom: Float, vararg bars: String) {
    bars.forEach { bar ->
      assertTrue("$what ends at $bottom, below $bar at ${top(bar)}", bottom <= top(bar) + 0.5f)
    }
  }

  private fun openTab(tag: String) {
    waitForTag(tag)
    rule.onNodeWithTag(tag).performClick()
  }

  private fun lastRowAboveBars(list: String, lastRow: () -> SemanticsNode, vararg bars: String) {
    scrollToEnd(list)
    assertAbove("last row of $list", lastRow().boundsInRoot.bottom, *bars)
  }

  private fun taggedRow(tag: String): () -> SemanticsNode = {
    rule.onNodeWithTag(tag).fetchSemanticsNode()
  }

  private fun listenOn(tab: String) {
    openTab("tab_live")
    waitForTag("live_idle")
    rule.runOnUiThread { app().container.liveSessionController.start() }
    waitForTag("live_minimise")
    rule.onNodeWithTag("live_minimise").performClick()
    waitForTag("listening_bar")
    rule.onNodeWithTag(tab).performClick()
  }

  private fun stopListening() = rule.runOnUiThread { app().container.liveSessionController.stop() }

  @Test
  fun history_translations_lastRowAboveTheBars() {
    show()
    openTab("tab_history")
    lastRowAboveBars("history_list", taggedRow("history_item_1"), "bottom_bars")
  }

  @Test
  fun history_sessions_lastRowAboveTheBars() {
    show()
    openTab("tab_history")
    openTab("history_tab_sessions")
    lastRowAboveBars("sessions_list", taggedRow("session_item_1"), "bottom_bars")
  }

  @Test
  fun glossary_lastRowAboveTheBarsAndAdd_andOpensTheEditor() {
    show()
    openTab("tab_glossary")
    val last = "term %02d".format(COUNT - 1)
    lastRowAboveBars(
      "glossary_list",
      { rule.onNodeWithText(last).fetchSemanticsNode() },
      "bottom_bars",
      "glossary_add",
    )
    rule.onNodeWithText(last).performClick()
    waitForTag("editor_term")
  }

  @Test
  fun listening_glossary_lastRowAboveTheListeningBar() {
    show()
    try {
      listenOn("tab_glossary")
      waitForTag("glossary_list")
      val last = "term %02d".format(COUNT - 1)
      lastRowAboveBars(
        "glossary_list",
        { rule.onNodeWithText(last).fetchSemanticsNode() },
        "listening_bar",
        "glossary_add",
      )
    } finally {
      stopListening()
    }
  }

  @Test
  fun listening_translations_lastRowAboveTheListeningBar() {
    show()
    try {
      listenOn("tab_history")
      lastRowAboveBars("history_list", taggedRow("history_item_1"), "listening_bar")
    } finally {
      stopListening()
    }
  }

  @Test
  fun listening_sessions_lastRowAboveTheListeningBar() {
    show()
    try {
      listenOn("tab_history")
      openTab("history_tab_sessions")
      lastRowAboveBars("sessions_list", taggedRow("session_item_1"), "listening_bar")
    } finally {
      stopListening()
    }
  }

  @Test
  fun translate_lastChildAboveTheBars() {
    show()
    waitForTag("translate_scroll")
    scrollBy(rule.onNodeWithTag("translate_scroll").fetchSemanticsNode())
    assertAbove(
      "Dịch content",
      lowestBottomIn(rule.onNodeWithTag("translate_scroll").fetchSemanticsNode()),
      "bottom_bars",
    )
  }

  @Test
  fun liveIdle_lastChildAboveTheBars() {
    show()
    openTab("tab_live")
    waitForTag("live_idle")
    // The readiness rows and the latest session arrive after the first frame.
    waitForTag("live_continue")
    rule.waitForIdle()
    scrollBy(rule.onNodeWithTag("live_idle").fetchSemanticsNode())
    assertAbove(
      "Trực tiếp content",
      lowestBottomIn(rule.onNodeWithTag("live_idle").fetchSemanticsNode()),
      "bottom_bars",
    )
  }

  private fun deleteFirstRow() {
    waitForTag("history_item_$COUNT")
    val config = rule.onNodeWithTag("history_item_$COUNT").fetchSemanticsNode().config
    val delete = config[SemanticsActions.CustomActions].first { it.label == "Xoá" }
    rule.runOnUiThread { delete.action() }
    waitForTag("history_undo_bar")
    rule.waitForIdle()
  }

  private fun assertUndoAbove(vararg bars: String) {
    assertAbove("undo bar", bottom("history_undo_bar"), *bars)
    rule.onNodeWithTag("history_undo").assertIsDisplayed().assertHasClickAction()
  }

  @Test
  fun history_undoBar_aboveTheBars() {
    show()
    openTab("tab_history")
    deleteFirstRow()
    assertUndoAbove("bottom_bars")
  }

  @Test
  fun listening_history_undoBar_aboveTheListeningBar() {
    show()
    try {
      listenOn("tab_history")
      deleteFirstRow()
      assertUndoAbove("listening_bar", "bottom_bars")
    } finally {
      stopListening()
    }
  }

  private fun pasteWithEmptyClipboard() {
    waitForTag("translate_paste")
    rule.onNodeWithTag("translate_paste").performClick()
    waitForTag("translate_snackbar")
    rule.onNodeWithText("Clipboard không có chữ").assertIsDisplayed()
    rule.waitForIdle()
  }

  @Test
  fun translate_snackbar_aboveTheBars() {
    show()
    pasteWithEmptyClipboard()
    assertAbove("snackbar", bottom("translate_snackbar"), "bottom_bars")
  }

  @Test
  fun listening_translate_snackbar_aboveTheListeningBar() {
    show()
    try {
      listenOn("tab_translate")
      pasteWithEmptyClipboard()
      assertAbove("snackbar", bottom("translate_snackbar"), "listening_bar", "bottom_bars")
    } finally {
      stopListening()
    }
  }
}
