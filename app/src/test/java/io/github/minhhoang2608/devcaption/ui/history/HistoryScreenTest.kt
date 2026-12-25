package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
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
class HistoryScreenTest {
  @get:Rule val rule = createComposeRule()

  private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
  private val now = millis("2026-12-23T12:00:00")
  private val rebase =
    HistoryItem(
      5,
      "Please rebase onto dev.",
      "Nhớ rebase lên nhánh dev.",
      Direction.EN_VI,
      "OpenRouter · free",
      favorite = true,
      createdAt = millis("2026-12-23T10:12:00"),
    )
  private val traffic =
    rebase.copy(
      id = 4,
      source = "The service returns 502.",
      result = "Service trả về 502.",
      favorite = false,
      createdAt = millis("2026-12-23T09:40:00"),
    )
  private val ticket =
    HistoryItem(
      3,
      "Mình đã assign ticket này.",
      "I assigned this ticket.",
      Direction.VI_EN,
      "ML Kit · offline",
      createdAt = millis("2026-12-22T17:25:00"),
    )
  private val rollout =
    rebase.copy(
      id = 2,
      source = "We will roll out later.",
      result = "Mình sẽ triển khai sau.",
      favorite = false,
      createdAt = millis("2026-12-21T08:05:00"),
    )
  private val items = listOf(rebase, traffic, ticket, rollout)
  private val calls = mutableListOf<String>()

  private fun millis(local: String) = Instant.parse(local + "Z").toEpochMilli() - 7 * 3_600_000L

  private fun show(
    state: HistoryUiState = HistoryUiState(items = items, nowMillis = now),
    dark: Boolean = false,
    fontScale: Float = 1f,
    sessionDeleted: Boolean = false,
    shellInset: Dp = 0.dp,
  ) {
    var tab by mutableStateOf(HistoryTab.Translations)
    rule.setContent {
      CompositionLocalProvider(
        LocalDensity provides Density(1f, fontScale),
        LocalShellBottomInset provides shellInset,
      ) {
        DevCaptionTheme(darkTheme = dark) {
          HistoryScreen(
            state = state,
            onQueryChange = { calls += "q:$it" },
            onFavoritesOnlyChange = { calls += "fav:$it" },
            onToggleFavorite = { id, f -> calls += "star:$id:$f" },
            onOpen = { calls += "open:${it.id}" },
            onDelete = { calls += "delete:${it.id}" },
            onUndo = { calls += "undo" },
            selectedTab = tab,
            onTabChange = { tab = it },
            zone = zone,
            sessionDeleted = sessionDeleted,
            onSessionUndo = { calls += "session-undo" },
            sessionsContent = { Text("sessions-here") },
          )
        }
      }
    }
  }

  private fun unmerged(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true)

  private fun bounds(tag: String) = unmerged(tag).getUnclippedBoundsInRoot()

  @Test
  fun translations_showSelectorSearchAndFilters() {
    show()
    rule.onNodeWithTag("history_tab_translations").assertTextEquals("Bản dịch").assertIsSelected()
    rule.onNodeWithTag("history_tab_sessions").assertTextEquals("Phiên họp").assertIsNotSelected()
    rule.onNodeWithText("Tìm, gõ không dấu cũng được").assertIsDisplayed()
    rule.onNodeWithTag("history_filter_all").assertTextEquals("Tất cả").assertIsSelected()
    rule
      .onNodeWithTag("history_filter_favorites")
      .assertTextEquals("Yêu thích")
      .assertIsNotSelected()
  }

  // Touches on a clipped row with uneven corners need real paths, which legacy graphics lack.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun sessions_hideTheFiltersAndRows_andTranslationsComeBack() {
    show()
    rule.onNodeWithTag("history_tab_sessions").performClick()
    rule.onNodeWithTag("history_tab_sessions").assertIsSelected()
    rule.onNodeWithText("sessions-here").assertIsDisplayed()
    rule.onNodeWithTag("history_item_5").assertDoesNotExist()
    rule.onNodeWithTag("history_filter_all").assertDoesNotExist()
    rule.onNodeWithTag("history_filter_favorites").assertDoesNotExist()
    rule.onNodeWithTag("history_tab_translations").performClick()
    rule.onNodeWithTag("history_item_5").assertIsDisplayed()
    rule.onNodeWithTag("history_star_4").performClick()
    assertEquals(listOf("star:4:true"), calls)
  }

  @Test
  fun dayHeadersPrecedeTheirRows() {
    show()
    val tops =
      listOf(
          rule.onNodeWithText("Hôm nay"),
          rule.onNodeWithTag("history_item_5"),
          rule.onNodeWithTag("history_item_4"),
          rule.onNodeWithText("Hôm qua"),
          rule.onNodeWithTag("history_item_3"),
          rule.onNodeWithText("21/12"),
          rule.onNodeWithTag("history_item_2"),
        )
        .map { it.assertIsDisplayed().getUnclippedBoundsInRoot().top.value }
    assertEquals(tops.sorted(), tops)
    assertEquals(tops.size, tops.distinct().size)
  }

  @Test
  fun eachRowShowsAllItsFields() {
    show()
    unmerged("history_result_5").assertTextEquals("Nhớ rebase lên nhánh dev.")
    unmerged("history_source_5").assertTextEquals("Please rebase onto dev.")
    unmerged("history_meta_5").assertTextEquals("EN → VI · OpenRouter · 10:12")
    rule.onNodeWithTag("history_star_5").assertIsDisplayed().assertIsOn()
    unmerged("history_result_3").assertTextEquals("I assigned this ticket.")
    unmerged("history_source_3").assertTextEquals("Mình đã assign ticket này.")
    unmerged("history_meta_3").assertTextEquals("VI → EN · ML Kit · 17:25")
    rule.onNodeWithTag("history_star_3").assertIsDisplayed().assertIsOff()
  }

  private fun assertMatchIsHighlighted(scheme: ColorScheme) {
    unmerged("history_result_2").assertTextEquals("Mình sẽ triển khai sau.")
    val text =
      unmerged("history_result_2").fetchSemanticsNode().config[SemanticsProperties.Text].single()
    val span = text.spanStyles.single()
    assertEquals("triển khai", text.text.substring(span.start, span.end))
    assertEquals(scheme.primaryContainer, span.item.background)
    assertEquals(scheme.onPrimaryContainer, span.item.color)
    val source =
      unmerged("history_source_2").fetchSemanticsNode().config[SemanticsProperties.Text].single()
    assertTrue(source.spanStyles.isEmpty())
  }

  private val searching =
    HistoryUiState(query = "trien khai", items = listOf(rollout), nowMillis = now)

  @Test
  fun searchWithoutDiacritics_highlightsTheMatch() {
    show(searching)
    assertMatchIsHighlighted(lightDevCaptionScheme())
  }

  @Test
  fun searchHighlight_usesTheDarkTokens() {
    show(searching, dark = true)
    assertMatchIsHighlighted(darkDevCaptionScheme())
  }

  @Test
  fun searchResults_haveNoHeaders_andSayTheDayInTheRow() {
    show(HistoryUiState(query = "e", items = items, nowMillis = now))
    rule.onNodeWithText("Hôm nay").assertDoesNotExist()
    rule.onNodeWithText("Hôm qua").assertDoesNotExist()
    unmerged("history_meta_5").assertTextEquals("EN → VI · OpenRouter · 10:12")
    unmerged("history_meta_3").assertTextEquals("VI → EN · ML Kit · Hôm qua, 17:25")
    unmerged("history_meta_2").assertTextEquals("EN → VI · OpenRouter · 21/12, 08:05")
    // One card: rows of different days touch and are split by a divider.
    assertEquals(bounds("history_item_4").bottom, bounds("history_divider_3").top)
  }

  @Test
  fun favorites_selectTheFilter_andHaveNoHeaders() {
    show(HistoryUiState(favoritesOnly = true, items = listOf(rebase), nowMillis = now))
    rule.onNodeWithTag("history_filter_favorites").assertIsSelected()
    rule.onNodeWithTag("history_filter_all").assertIsNotSelected()
    rule.onNodeWithText("Hôm nay").assertDoesNotExist()
    rule.onNodeWithTag("history_item_5").assertIsDisplayed()
  }

  // Native for the same reason as above.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun interactionsCallBack() {
    show()
    rule.onNodeWithTag("history_search").performTextInput("x")
    rule.onNodeWithTag("history_filter_favorites").performClick()
    rule.onNodeWithTag("history_filter_all").performClick()
    rule.onNodeWithTag("history_star_4").performClick()
    rule.onNodeWithTag("history_star_5").performClick()
    rule.onNodeWithTag("history_item_3").performClick()
    assertEquals(
      listOf("q:x", "fav:true", "fav:false", "star:4:true", "star:5:false", "open:3"),
      calls,
    )
  }

  @Test
  fun cardsHave16dpInset_andADividerOnlyBetweenRows() {
    show()
    val root = rule.onRoot().getUnclippedBoundsInRoot()
    for (tag in listOf("history_search", "history_item_5", "history_divider_4")) {
      assertEquals(tag, 16.dp, bounds(tag).left - root.left)
      assertEquals(tag, 16.dp, root.right - bounds(tag).right)
    }
    unmerged("history_divider_4").assertHeightIsEqualTo(1.dp)
    for (id in listOf(5, 3, 2)) unmerged("history_divider_$id").assertDoesNotExist()
  }

  @Test
  fun swipeToEitherSide_deletesTheRow() {
    show()
    rule.onNodeWithTag("history_item_4").performTouchInput { swipeLeft() }
    rule.onNodeWithTag("history_item_3").performTouchInput { swipeRight() }
    rule.waitForIdle()
    assertEquals(listOf("delete:4", "delete:3"), calls)
  }

  @Test
  fun shortSlowSwipe_goesBack() {
    show()
    rule.onNodeWithTag("history_item_4").performTouchInput {
      swipe(center, center - Offset(100f, 0f), durationMillis = 1_000)
    }
    rule.waitForIdle()
    assertTrue(calls.isEmpty())
    assertEquals(16.dp, bounds("history_item_4").left)
  }

  @Test
  fun rowHasADeleteActionForTalkBack() {
    show()
    val action =
      rule
        .onNodeWithTag("history_item_4")
        .fetchSemanticsNode()
        .config[SemanticsActions.CustomActions]
        .single()
    assertEquals("Xoá", action.label)
    rule.runOnUiThread { assertTrue(action.action()) }
    assertEquals(listOf("delete:4"), calls)
  }

  @Test
  fun sessionUndoBar_sitsAboveTheShellInset_andCallsUndo() {
    show(sessionDeleted = true, shellInset = 120.dp)
    rule.onNodeWithText("Đã xoá 1 phiên").assertIsDisplayed()
    rule.onNodeWithTag("history_undo_bar").assertDoesNotExist()
    val rootHeight = rule.onRoot().getUnclippedBoundsInRoot().bottom
    val bar = rule.onNodeWithTag("sessions_undo_bar").getUnclippedBoundsInRoot()
    assertTrue(bar.bottom <= rootHeight - 120.dp)
    rule.onNodeWithTag("sessions_undo").assertTextEquals("Hoàn tác").performClick()
    assertEquals(listOf("session-undo"), calls)
  }

  @Test
  fun undoMessage_showsOnlyAfterADelete() {
    show()
    rule.onNodeWithText("Đã xoá 1 bản dịch").assertDoesNotExist()
    rule.onNodeWithTag("history_undo").assertDoesNotExist()
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun undoMessage_isTouchableAndNotCut_atDoubleFontSize() {
    show(HistoryUiState(items = items, nowMillis = now, deleted = rollout), fontScale = 2f)
    val message = rule.onNodeWithText("Đã xoá 1 bản dịch").assertIsDisplayed()
    assertFalse(message.layout().hasVisualOverflow)
    val undo = rule.onNodeWithTag("history_undo").assertIsDisplayed().assertTextEquals("Hoàn tác")
    undo.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
    // hasVisualOverflow is always true for a text that wraps its width: the layout read here has a
    // paragraph as wide as the space on offer. So check that the whole line fits the label.
    val label = undo.layout()
    assertTrue("undo width", label.multiParagraph.maxIntrinsicWidth <= label.size.width + 1f)
    assertTrue("undo height", label.multiParagraph.height <= label.size.height + 1f)
    assertEquals(listOf("undo"), calls)
  }

  private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
    val out = mutableListOf<TextLayoutResult>()
    fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
    return out.single()
  }

  // Real font metrics, so the measured text is the one a phone would draw.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun doubleFontSize_controlsAreTouchableAndNotCut_lastRowIsReachable() {
    show(fontScale = 2f)
    for (tag in
      listOf(
        "history_tab_translations",
        "history_tab_sessions",
        "history_filter_all",
        "history_filter_favorites",
      )) {
      val part = rule.onNodeWithTag(tag)
      part.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
      // Density is 1, so dp and px are the same here.
      val height = part.getUnclippedBoundsInRoot().run { bottom - top }.value
      assertTrue("$tag height", part.layout().multiParagraph.height <= height + 1f)
    }
    rule.onNodeWithTag("history_list").performScrollToNode(hasTestTag("history_item_2"))
    rule.onNodeWithTag("history_item_2").assertIsDisplayed()
    rule.onNodeWithTag("history_star_2").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    assertFalse(unmerged("history_result_2").layout().hasVisualOverflow)
    assertFalse(unmerged("history_meta_2").layout().hasVisualOverflow)
  }
}
