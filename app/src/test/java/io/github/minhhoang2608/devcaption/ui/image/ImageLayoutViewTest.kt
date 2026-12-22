package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.minhhoang2608.devcaption.data.fake.FakeImageSource
import io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeTextRecognizer
import io.github.minhhoang2608.devcaption.data.fake.LayoutScenario
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageProgress
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageLayoutViewTest {
  @get:Rule val rule = createComposeRule()

  private fun done(scenario: LayoutScenario) = runBlocking {
    FakeImageTranslator(FakeImageSource(), FakeTextRecognizer(), 0, layout = scenario)
      .translate(ImageRef("x"), null)
      .filterIsInstance<ImageProgress.Done>()
      .first()
      .result
  }

  private fun show(blocks: List<ImageBlock>) =
    rule.setContent { DevCaptionTheme { Column { LayoutBlocks(blocks) } } }

  private fun tops(vararg tags: String) =
    tags.map {
      rule.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
    }

  @Test
  fun chat_fixture() {
    val result = done(LayoutScenario.CHAT)
    assertEquals(LayoutKind.AI, result.layoutKind)
    show(result.blocks)
    val t = tops("image_msg_0", "image_msg_1", "image_msg_2", "image_msg_3")
    assertEquals(t.sorted(), t)
    fun side(i: Int) =
      rule
        .onNodeWithTag("image_msg_$i")
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.ContentDescription)
        ?.firstOrNull()
    assertEquals(
      listOf("image_msg_left", "image_msg_right", "image_msg_left", "image_msg_left"),
      (0..3).map { side(it) },
    )
    listOf("Minh", "Tôi", "Người A").forEach { name ->
      val n = rule.onAllNodesWithText(name).fetchSemanticsNodes().size
      assertEquals(name, if (name == "Minh") 2 else 1, n)
    }
    listOf("10:01", "10:02", "10:03").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
  }

  @Test
  fun sameSenderRunShowsNameOnce() {
    val msgs = done(LayoutScenario.CHAT).blocks
    val two = listOf(msgs[0], msgs[0].copy(translation = "vi:again"))
    show(two)
    assertEquals(1, rule.onAllNodesWithTag("image_msg_name_0").fetchSemanticsNodes().size)
    assertEquals(0, rule.onAllNodesWithTag("image_msg_name_1").fetchSemanticsNodes().size)
  }

  @Test
  fun codeBlockKeepsSourceWhenTranslated() {
    val blog = done(LayoutScenario.BLOG).blocks
    show(listOf(blog[5].copy(translation = "vi:x")))
    rule.onNodeWithTag("image_code_0").assertTextEquals("val x = 1")
  }

  private fun textStyle(tag: String): TextStyle {
    val results = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithTag(tag)
      .fetchSemanticsNode()
      .config[SemanticsActions.GetTextLayoutResult]
      .action
      ?.invoke(results)
    return results.first().layoutInput.style
  }

  private fun assertScrollsHorizontally(tag: String) {
    val config = rule.onNodeWithTag(tag).fetchSemanticsNode().config
    assertTrue(tag, config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null)
  }

  @Test
  fun blog_fixture() {
    val blog = done(LayoutScenario.BLOG).blocks
    val ui =
      ImageBlock(
        listOf(RecognizedLine(99, "Save", TextBox(0, 0, 1, 1))),
        BlockType.UI,
        translation = "Lưu",
      )
    show(blog + ui)
    // Level 5 in the fixture is clamped to level 3 (15sp).
    listOf("image_heading_1_0" to 20f, "image_heading_2_1" to 17f, "image_heading_3_2" to 15f)
      .forEach { (tag, size) ->
        val style = textStyle(tag)
        assertEquals(tag, size, style.fontSize.value, 0.01f)
        assertEquals(tag, FontWeight.Bold, style.fontWeight)
      }
    rule.onNodeWithText("•").assertIsDisplayed()
    rule.onNodeWithText("2.").assertIsDisplayed()
    rule.onNodeWithTag("image_code_5").assertTextEquals("val x = 1")
    assertEquals(FontFamily.Monospace, textStyle("image_code_5").fontFamily)
    assertScrollsHorizontally("image_code_5")
    rule.onNodeWithTag("image_table_0").assertIsDisplayed()
    assertScrollsHorizontally("image_table_0")
    rule.onNodeWithText("vi:Name").assertIsDisplayed()
    rule.onNodeWithText("vi:Value").assertIsDisplayed()
    val (u, o) = tops("image_ui_${blog.size}", "image_ui_original_${blog.size}")
    assertTrue(o > u)
  }
}
