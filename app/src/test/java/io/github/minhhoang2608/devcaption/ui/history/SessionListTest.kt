package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
// Legacy graphics can't tell whether a tap is inside a row with uneven corners.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionListTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()
  private val now = millis("2026-12-23T12:00:00")
  private val today =
    SessionSummary(4, "Retro", millis("2026-12-23T08:15:00"), 59, 0, 0, speakerCount = 1)
  private val review =
    SessionSummary(3, "Sprint review API", millis("2026-12-22T14:00:00"), 47 * 60, 212, 9, 3)
  private val daily = SessionSummary(2, "Họp triển khai", millis("2026-12-21T09:30:00"), 990, 74, 0)
  private val old = SessionSummary(1, "Kick-off", millis("2025-11-02T16:05:00"), 3_600, 5, 31)
  private val all = listOf(today, review, daily, old)

  /** [local] is a time in Viet Nam. */
  private fun millis(local: String) = Instant.parse(local + "Z").toEpochMilli() - 7 * 3_600_000L

  private fun show(state: SessionsUiState = SessionsUiState("", all, now), fontScale: Float = 1f) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme(darkTheme = false) {
          SessionList(
            state = state,
            onQueryChange = { calls += "q:$it" },
            onOpen = { calls += "open:$it" },
            onDelete = { calls += "delete:$it" },
            zone = ZoneId.of("Asia/Ho_Chi_Minh"),
          )
        }
      }
    }

  private fun unmerged(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true)

  private fun bounds(tag: String) = unmerged(tag).getUnclippedBoundsInRoot()

  @Test
  fun eachRowShowsNameTimeDurationAndCounts() {
    show()
    rule.onNodeWithText("Tìm, gõ không dấu cũng được").assertIsDisplayed()
    val expected =
      mapOf(
        4 to listOf("Retro", "Hôm nay, 08:15 · 59 giây", "LLM 0 · offline 0"),
        3 to listOf("Sprint review API", "Hôm qua, 14:00 · 47 phút", "LLM 212 · offline 9"),
        2 to listOf("Họp triển khai", "21/12, 09:30 · 16 phút", "LLM 74 · offline 0"),
        1 to listOf("Kick-off", "02/11/2025, 16:05 · 60 phút", "LLM 5 · offline 31"),
      )
    expected.forEach { (id, texts) ->
      val (title, time, counts) = texts
      unmerged("session_title_$id").assertIsDisplayed().assertTextEquals(title)
      unmerged("session_time_$id").assertIsDisplayed().assertTextEquals(time)
      unmerged("session_counts_$id").assertIsDisplayed().assertTextEquals(counts)
      // TalkBack reads the row as one item.
      rule.onNodeWithTag("session_item_$id").assertTextContains(title).assertTextContains(counts)
    }
  }

  @Test
  fun row_showsFlooredMinutesFor750Seconds_andSecondsFor45() {
    show(
      SessionsUiState("", listOf(today.copy(durationSec = 750), review.copy(durationSec = 45)), now)
    )
    unmerged("session_time_4").assertTextEquals("Hôm nay, 08:15 · 12 phút")
    unmerged("session_time_3").assertTextEquals("Hôm qua, 14:00 · 45 giây")
  }

  @Test
  fun defaultName_hidesTheRepeatedTime_andKeepsDurationAndCounts() {
    val started = millis("2026-12-23T08:15:00")
    val seconds = today.copy(title = "Phiên 23/12/2026 08:15", llmCalls = 3, offlineCalls = 1)
    show(SessionsUiState("", listOf(seconds), now))
    unmerged("session_time_4").assertTextEquals("59 giây")
    unmerged("session_counts_4").assertTextEquals("LLM 3 · offline 1")
    assertEquals(started, seconds.startedAtMillis)
  }

  @Test
  fun defaultName_withMinutes_showsOnlyTheDuration() {
    val session = today.copy(title = "Phiên 23/12/2026 08:15", durationSec = 47 * 60)
    show(SessionsUiState("", listOf(session), now))
    unmerged("session_time_4").assertTextEquals("47 phút")
  }

  @Test
  fun renamedSession_stillShowsTimeAndDuration() {
    val session = today.copy(title = "Sprint review", llmCalls = 3, offlineCalls = 1)
    show(SessionsUiState("", listOf(session), now))
    unmerged("session_time_4").assertTextEquals("Hôm nay, 08:15 · 59 giây")
    unmerged("session_counts_4").assertTextEquals("LLM 3 · offline 1")
  }

  @Test
  fun defaultNameOfAnotherMinute_isTreatedAsCustom() {
    val session = today.copy(title = "Phiên 23/12/2026 08:16")
    show(SessionsUiState("", listOf(session), now))
    unmerged("session_time_4").assertTextEquals("Hôm nay, 08:15 · 59 giây")
  }

  @Test
  fun tapOnAnyRow_opensItsTranscript_andTypingSearches() {
    show()
    for (id in listOf(4, 3, 1)) rule.onNodeWithTag("session_item_$id").performClick()
    rule.onNodeWithTag("sessions_search").performTextInput("x")
    assertEquals(listOf("open:4", "open:3", "open:1", "q:x"), calls)
  }

  @Test
  fun rowsAreOneCardWith16dpInset_andADividerOnlyBetweenThem() {
    show()
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    for (tag in listOf("sessions_search", "session_item_4", "session_divider_3")) {
      assertEquals(tag, 16.dp, bounds(tag).left - root.left)
      assertEquals(tag, 16.dp, root.right - bounds(tag).right)
    }
    assertEquals(12.dp, bounds("sessions_search").top - root.top)
    assertEquals(12.dp, bounds("session_item_4").top - bounds("sessions_search").bottom)
    unmerged("session_divider_4").assertDoesNotExist()
    unmerged("session_divider_3").assertHeightIsEqualTo(1.dp)
    assertEquals(bounds("session_item_4").bottom, bounds("session_divider_3").top)
  }

  @Test
  fun searchWithoutDiacritics_highlightsTheMatchInTheName() {
    show(SessionsUiState("trien khai", listOf(daily), now))
    val text =
      unmerged("session_title_2").fetchSemanticsNode().config[SemanticsProperties.Text].single()
    val span = text.spanStyles.single()
    assertEquals("triển khai", text.text.substring(span.start, span.end))
    assertEquals(lightDevCaptionScheme().primaryContainer, span.item.background)
  }

  @Test
  fun doubleFontSize_cutsNoText() {
    show(SessionsUiState("", listOf(review), now), fontScale = 2f)
    rule.onNodeWithTag("session_item_3").assertHeightIsAtLeast(48.dp).assertIsDisplayed()
    for (tag in listOf("session_title_3", "session_time_3", "session_counts_3")) {
      val out = mutableListOf<TextLayoutResult>()
      val node = unmerged(tag).fetchSemanticsNode()
      node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
      val paragraph = out.single().multiParagraph
      assertFalse("$tag loses lines", paragraph.didExceedMaxLines)
      assertTrue("$tag height", paragraph.height <= node.size.height + 1f)
      assertTrue("$tag longest word", paragraph.minIntrinsicWidth <= node.size.width + 1f)
    }
  }

  @Test
  fun swipeLeft_deletesTheRow() {
    show()
    rule.onNodeWithTag("session_item_3").performTouchInput { swipeLeft() }
    rule.waitForIdle()
    assertEquals(listOf("delete:3"), calls)
  }

  @Test
  fun rowHasADeleteActionForTalkBack() {
    show()
    val action =
      rule
        .onNodeWithTag("session_item_3")
        .fetchSemanticsNode()
        .config[SemanticsActions.CustomActions]
        .single()
    assertEquals("Xoá", action.label)
    rule.runOnUiThread { assertTrue(action.action()) }
    assertEquals(listOf("delete:3"), calls)
  }

  @Test
  fun recordingRow_cannotBeDeleted() {
    show(SessionsUiState("", all, now, recordingId = 4))
    val config = rule.onNodeWithTag("session_item_4").fetchSemanticsNode().config
    assertFalse(config.contains(SemanticsActions.CustomActions))
    rule.onNodeWithTag("session_item_4").performTouchInput { swipeLeft() }
    rule.waitForIdle()
    assertFalse(calls.any { it.startsWith("delete") })
  }
}
