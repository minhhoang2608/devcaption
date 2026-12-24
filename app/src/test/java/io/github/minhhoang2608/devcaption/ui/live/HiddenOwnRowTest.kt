package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HiddenOwnRowTest {
  @get:Rule val rule = createComposeRule()

  private val hidden = LiveCaptionItem.Hidden(speakerIndex = 1, connection = 2, firstCaptionId = 2)

  private fun card(id: Long) =
    LiveCaptionItem.Card(Caption(id, 0, "Caption $id", "Phụ đề $id", CaptionSource.Online, false))

  private var items by mutableStateOf<List<LiveCaptionItem>>(emptyList())
  private var clicked: LiveCaptionItem.Hidden? = null

  private fun show() =
    rule.setContent {
      DevCaptionTheme { CaptionList(items, 20, 14, Modifier, onHiddenClick = { clicked = it }) }
    }

  @Test
  fun placeholderShowsCopy_a11yLabel_andIsTappable() {
    items = listOf(card(1), hidden, card(3))
    show()
    val node = rule.onNodeWithTag("caption_hidden_own")
    node.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    val config = node.fetchSemanticsNode().config
    assertEquals(
      listOf("Câu của tôi đã ẩn. Bấm để hiện lại"),
      config.getOrNull(SemanticsProperties.ContentDescription),
    )
    node.performClick()
    assertEquals(hidden, clicked)
  }

  @Test
  fun placeholder_mergedNode_exposesVisibleText() {
    items = listOf(card(1), hidden)
    show()
    rule.onNodeWithText("Câu của tôi đã ẩn").assertIsDisplayed().performClick()
    assertEquals(hidden, clicked)
  }

  @Test
  fun placeholderTextStartsAtTheCaptionTextColumn() {
    items = listOf(card(1), hidden)
    show()
    val placeholder =
      rule.onNodeWithText("Câu của tôi đã ẩn", useUnmergedTree = true).getUnclippedBoundsInRoot()
    val caption = rule.onNodeWithText("Phụ đề 1", useUnmergedTree = true).getUnclippedBoundsInRoot()
    assertEquals(caption.left, placeholder.left)
  }

  @Test
  fun placeholderText_is13sp_muted_withoutAvatarOrSpeakerLine() {
    items = listOf(card(1), hidden)
    var muted = Color.Unspecified
    rule.setContent {
      DevCaptionTheme {
        muted = MaterialTheme.colorScheme.onSurfaceVariant
        CaptionList(items, 20, 14, Modifier, onHiddenClick = { clicked = it })
      }
    }
    val text = rule.onNodeWithText("Câu của tôi đã ẩn", useUnmergedTree = true)
    val results = mutableListOf<TextLayoutResult>()
    text.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    val style = results.single().layoutInput.style
    assertEquals(13.sp, style.fontSize)
    assertEquals(muted, style.color)
    rule
      .onNodeWithTag("caption_hidden_own", useUnmergedTree = true)
      .onChildren()
      .assertCountEquals(1)
    assertEquals(
      0,
      rule
        .onAllNodesWithTag("caption_speaker", useUnmergedTree = true)
        .fetchSemanticsNodes()
        .count { node ->
          generateSequence(node.parent) { it.parent }
            .any { p -> p.config.getOrNull(SemanticsProperties.TestTag) == "caption_hidden_own" }
        },
    )
    rule.onNodeWithTag("caption_avatar").assertExists() // the card's own avatar only
  }

  @Test
  fun keys_ofPlaceholderAndCards_differ() {
    assertNotEquals(hidden.key, card(2).key)
  }

  @Test
  fun unmark_whileFollowing_keepsTheLastItemVisible() {
    items = listOf(card(1), hidden, card(3))
    show()
    rule.waitForIdle()
    items = listOf(card(1), card(2), card(3), card(4))
    rule.waitForIdle()
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
    rule.onNodeWithTag("caption_hidden_own").assertDoesNotExist()
    rule.onNodeWithText("Phụ đề 4").assertIsDisplayed()
  }

  @Test
  fun unmarkWhileScrolledUpDoesNotMoveFirstVisibleItem() {
    val cards = (1L..12L).map { card(it) }
    val below = LiveCaptionItem.Hidden(speakerIndex = 1, connection = 2, firstCaptionId = 13)
    items = cards + below
    rule.setContent {
      DevCaptionTheme {
        Box(Modifier.height(240.dp)) {
          CaptionList(items, 20, 14, Modifier, onHiddenClick = { clicked = it })
        }
      }
    }
    rule.waitForIdle()
    rule.onNode(hasScrollAction()).performTouchInput { swipeDown() }
    rule.waitForIdle()
    val firstBefore = firstVisible()
    val topBefore = rule.onNodeWithText(firstBefore).getUnclippedBoundsInRoot().top
    items = cards + (13L..15L).map { card(it) }
    rule.waitForIdle()
    assertEquals(firstBefore, firstVisible())
    assertEquals(topBefore, rule.onNodeWithText(firstBefore).getUnclippedBoundsInRoot().top)
  }

  /** The Vietnamese text of the top-most displayed card. */
  private fun firstVisible(): String =
    (1..15)
      .map { "Phụ đề $it" }
      .first { t ->
        rule.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty() &&
          rule.onNodeWithText(t).fetchSemanticsNode().boundsInRoot.top >= 0f
      }
}
