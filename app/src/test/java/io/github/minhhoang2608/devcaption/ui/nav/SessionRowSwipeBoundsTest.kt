package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards `.maestro/session-delete-undo.yaml`: the flow swipes at a fixed y (a percentage of the 640
 * px E2E screen) and that y must fall inside the `session_item_1` row, on first open and after a
 * transcript-menu delete followed by undo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-mdpi")
class SessionRowSwipeBoundsTest {
  @get:Rule val rule = createComposeRule()

  private val screenHeight = 640f

  private fun show() {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    rule.setContent {
      DevCaptionTheme {
        DevCaptionAppShell(
          windowInsets = WindowInsets(0.dp),
          historyRepository = FakeHistoryRepository(),
          sessionRepository = FakeSessionRepository(),
          liveSessionController = app.container.liveSessionController,
        )
      }
    }
  }

  private fun waitForTag(tag: String) =
    rule.waitUntil(5_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

  private fun rowBounds() = rule.onNodeWithTag("session_item_1").fetchSemanticsNode().boundsInRoot

  /** The percentages the Maestro flow swipes at, read from the flow so the two cannot drift. */
  private fun flowSwipePercents(): List<Float> {
    val flow =
      listOf(".maestro", "../.maestro", "../../.maestro")
        .map { File(it, "session-delete-undo.yaml") }
        .first { it.exists() }
    return Regex("""start: "\d+%, (\d+)%"""")
      .findAll(flow.readText())
      .map { it.groupValues[1].toFloat() }
      .toList()
  }

  private fun assertSwipesHitRow(label: String) {
    val b = rowBounds()
    println("session_item_1 bounds $label: top=${b.top} bottom=${b.bottom}")
    val percents = flowSwipePercents()
    assertTrue("flow has swipes", percents.size >= 2)
    percents.forEach {
      val y = it / 100f * screenHeight
      assertTrue("$label: swipe y=$y outside row ${b.top}..${b.bottom}", y > b.top && y < b.bottom)
    }
  }

  @Test
  fun flowSwipeY_isInsideTheSessionRow_openAndAfterDeleteUndo() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    waitForTag("session_item_1")
    assertSwipesHitRow("first open")
    rule.onNodeWithTag("session_item_1").performClick()
    rule.onNodeWithTag("transcript_more").performClick()
    rule.onNodeWithTag("transcript_delete").performClick()
    rule.onNodeWithTag("session_delete_confirm").performClick()
    waitForTag("sessions_undo")
    rule.onNodeWithTag("sessions_undo").performClick()
    waitForTag("session_item_1")
    assertSwipesHitRow("after undo")
  }

  @Test
  fun flowSwipeY_deletesTheRow_andIsInsideItAgainAfterSwipeDeleteUndo() {
    show()
    rule.onNodeWithTag("tab_history").performClick()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    waitForTag("session_item_1")
    val y = flowSwipePercents().first() / 100f * screenHeight
    // Swipe like the flow (90% -> 15% of the width) at the flow's y, in root coordinates.
    swipeAtFlowY(y)
    waitForTag("sessions_undo")
    rule.onNodeWithTag("sessions_undo").performClick()
    waitForTag("session_item_1")
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("sessions_undo_bar").fetchSemanticsNodes().isEmpty()
    }
    assertSwipesHitRow("after swipe delete + undo")
  }

  private fun swipeAtFlowY(y: Float) {
    val b = rowBounds()
    assertTrue("flow swipe y=$y outside row ${b.top}..${b.bottom}", y > b.top && y < b.bottom)
    val localY = y - b.top
    rule.onNodeWithTag("session_item_1").performTouchInput {
      swipe(start = Offset(width * 0.9f, localY), end = Offset(width * 0.15f, localY))
    }
  }
}
