package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.data.fake.FakeHistoryRepository
import io.github.minhhoang2608.devcaption.data.fake.FakeSessionRepository
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.SessionDeletion
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class HistoryRouteTest {
  @get:Rule val rule = createComposeRule()

  private val starred =
    HistoryItem(
      id = 1,
      source = "We will roll out later.",
      result = "Mình sẽ triển khai sau.",
      direction = Direction.EN_VI,
      engine = "OpenRouter · free",
      favorite = true,
      createdAt = 1_000,
    )
  private val other = starred.copy(id = 2, favorite = false, createdAt = 2_000)
  private val repository = FakeHistoryRepository(listOf(starred, other))
  private val sessions = FakeSessionRepository()
  private val recording = MutableStateFlow<Long?>(null)
  private val deletionScope = CoroutineScope(Dispatchers.Main)

  private fun stored() = runBlocking { repository.observe("", favoritesOnly = false).first() }

  private fun show(
    repository: HistoryRepository = this.repository,
    undoMillis: Long = HistoryViewModel.UNDO_MILLIS,
    deletedSessionRequest: Long? = null,
    onConsumed: () -> Unit = {},
  ) {
    rule.setContent {
      DevCaptionTheme {
        HistoryRoute(
          repository,
          sessions,
          onOpenItem = {},
          onOpenSession = {},
          onTryTranslate = {},
          onStartListening = {},
          deletedSessionRequest = deletedSessionRequest,
          onDeletedSessionConsumed = onConsumed,
          clock = Clock.fixed(Instant.ofEpochMilli(3_000), ZoneOffset.UTC),
          undoMillis = undoMillis,
          sessionDeletion = SessionDeletion(sessions, recording, undoMillis, deletionScope),
          recordingSessionId = recording,
        )
      }
    }
  }

  private fun showRows() {
    show()
    waitForRow(1, present = true)
  }

  private fun waitForRow(id: Int, present: Boolean) =
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("history_item_$id").fetchSemanticsNodes().isNotEmpty() == present
    }

  @Test
  fun longUndoWindow_keepsTheUndoBarPastFiveSeconds() {
    show(undoMillis = 30_000)
    waitForRow(1, present = true)
    rule.onNodeWithTag("history_item_1").performTouchInput { swipeLeft() }
    waitForRow(1, present = false)
    ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
    rule.waitForIdle()
    rule.onNodeWithTag("history_undo").assertIsDisplayed()
  }

  @Test
  fun swipeThenUndo_bringsTheSameRowBackInPlace() {
    showRows()
    rule.onNodeWithTag("history_item_1").performTouchInput { swipeLeft() }
    waitForRow(1, present = false)
    assertEquals(listOf(other), stored())
    rule.onNodeWithText("Đã xoá 1 bản dịch").assertIsDisplayed()
    rule.onNodeWithTag("history_undo").performClick()
    waitForRow(1, present = true)
    assertEquals(listOf(other, starred), stored())
    // Not left where the swipe ended.
    val row = rule.onNodeWithTag("history_item_1").assertIsDisplayed()
    assertEquals(16.dp, row.getUnclippedBoundsInRoot().left)
    rule.onNodeWithTag("history_star_1").assertIsOn()
    rule.onNodeWithText("Đã xoá 1 bản dịch").assertDoesNotExist()
  }

  @Test
  fun talkBackDelete_offersUndoForFiveSeconds() {
    showRows()
    val delete =
      rule
        .onNodeWithTag("history_item_1")
        .fetchSemanticsNode()
        .config[SemanticsActions.CustomActions]
        .single()
    rule.runOnUiThread { assertTrue(delete.action()) }
    waitForRow(1, present = false)
    rule.onNodeWithText("Đã xoá 1 bản dịch").assertIsDisplayed()
    ShadowLooper.idleMainLooper(HistoryViewModel.UNDO_MILLIS, TimeUnit.MILLISECONDS)
    rule.waitForIdle()
    rule.onNodeWithText("Đã xoá 1 bản dịch").assertDoesNotExist()
    assertEquals(listOf(other), stored())
  }

  @Test
  fun emptyState_waitsForTheListToBeRead() {
    val read = MutableSharedFlow<List<HistoryItem>>(replay = 1)
    show(
      object : HistoryRepository by repository {
        override fun observe(query: String, favoritesOnly: Boolean): Flow<List<HistoryItem>> = read
      }
    )
    rule.onNodeWithTag("history_list").assertExists()
    rule.onNodeWithTag("history_empty").assertDoesNotExist()
    assertTrue(read.tryEmit(emptyList()))
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("history_empty").fetchSemanticsNodes().isNotEmpty()
    }
    rule.onNodeWithTag("history_list").assertDoesNotExist()
  }

  @Test
  fun deletingTheLastRow_showsTheEmptyState_andUndoBringsTheListBack() {
    show(FakeHistoryRepository(listOf(starred)))
    waitForRow(1, present = true)
    rule.onNodeWithTag("history_item_1").performTouchInput { swipeLeft() }
    waitForRow(1, present = false)
    rule.onNodeWithTag("history_empty").assertIsDisplayed()
    rule.onNodeWithTag("history_undo").performClick()
    waitForRow(1, present = true)
    rule.onNodeWithTag("history_empty").assertDoesNotExist()
  }

  @Test
  fun sessionSwipeThenUndo_bringsTheRowBack() {
    show()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("session_item_1").fetchSemanticsNodes().isNotEmpty()
    }
    rule.onNodeWithTag("session_item_1").performTouchInput { swipeLeft() }
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("session_item_1").fetchSemanticsNodes().isEmpty()
    }
    rule.onNodeWithText("Đã xoá 1 phiên").assertIsDisplayed()
    rule.onNodeWithTag("sessions_undo").performClick()
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("session_item_1").fetchSemanticsNodes().isNotEmpty()
    }
    rule.onNodeWithText("Đã xoá 1 phiên").assertDoesNotExist()
  }

  @Test
  fun sessionSwipeUndoSwipe_deletesAgain() {
    show()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    repeat(2) {
      rule.waitUntil(5_000) {
        rule.onAllNodesWithTag("session_item_1").fetchSemanticsNodes().isNotEmpty()
      }
      rule.onNodeWithTag("session_item_1").performTouchInput { swipeLeft() }
      rule.waitUntil(5_000) {
        rule.onAllNodesWithTag("session_item_1").fetchSemanticsNodes().isEmpty()
      }
      rule.onNodeWithText("Đã xoá 1 phiên").assertIsDisplayed()
      if (it == 0) rule.onNodeWithTag("sessions_undo").performClick()
    }
  }

  @Test
  fun deletedSessionRequest_opensSessionsHidesTheRowAndOffersUndo() {
    var consumed = 0
    show(deletedSessionRequest = 1, onConsumed = { consumed++ })
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("sessions_undo_bar").fetchSemanticsNodes().isNotEmpty()
    }
    assertEquals(1, consumed)
    rule.onNodeWithText("Đã xoá 1 phiên").assertIsDisplayed()
    rule.onAllNodesWithTag("session_item_1").assertCountEquals(0)
    rule.onNodeWithTag("sessions_undo").performClick()
    rule.waitUntil(5_000) {
      rule.onAllNodesWithTag("session_item_1").fetchSemanticsNodes().isNotEmpty()
    }
    assertEquals(1, consumed)
  }
}
