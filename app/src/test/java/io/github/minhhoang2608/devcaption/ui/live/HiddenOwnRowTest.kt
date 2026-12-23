package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
  fun placeholderTextStartsAtTheCaptionTextColumn() {
    items = listOf(card(1), hidden)
    show()
    val row = rule.onNodeWithTag("caption_hidden_own").getUnclippedBoundsInRoot()
    assertEquals(56.dp, AvatarStart + AvatarSize + AvatarGap)
    assertNotEquals(0.dp, row.right - row.left)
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
  }
}
