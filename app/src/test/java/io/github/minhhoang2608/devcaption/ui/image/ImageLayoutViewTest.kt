package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.github.minhhoang2608.devcaption.data.fake.FakeImageSource
import io.github.minhhoang2608.devcaption.data.fake.FakeImageTranslator
import io.github.minhhoang2608.devcaption.data.fake.FakeTextRecognizer
import io.github.minhhoang2608.devcaption.data.fake.LayoutScenario
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageProgress
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.domain.image.MessageInfo
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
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
import org.robolectric.annotation.GraphicsMode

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
    rule.setContent { DevCaptionTheme(darkTheme = false) { Column { LayoutBlocks(blocks) } } }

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
    val width = rule.onRoot().getUnclippedBoundsInRoot().right
    fun bubble(i: Int) = rule.onNodeWithTag("image_msg_$i").getUnclippedBoundsInRoot()
    listOf(0, 2, 3).forEach { assertEquals(0.dp, bubble(it).left) }
    assertEquals(width.value, bubble(1).right.value, 1f)
    assertTrue(bubble(1).left > 0.dp)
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

  private fun message(
    sender: String,
    side: MessageSide,
    text: String = "Xong",
    time: String? = null,
  ) =
    ImageBlock(
      listOf(RecognizedLine(1, "Done", TextBox(0, 0, 1, 1))),
      BlockType.MESSAGE,
      text,
      message =
        MessageInfo(
          side,
          sender,
          timeLine = time?.let { RecognizedLine(2, it, TextBox(0, 0, 1, 1)) },
        ),
    )

  private fun color(tag: String) = textStyle(tag).color

  @Test
  fun bubbles_useOneColourPerPersonOnTheLeft_andTheContainerOnTheRight() {
    val left = MessageSide.LEFT
    show(
      listOf(
        message("Tôi", MessageSide.RIGHT, time = "10:00"),
        message("A", left, time = "10:01"),
        message("B", left),
        message("A", left),
      )
    )
    val colors = lightDevCaptionColors()
    val scheme = lightDevCaptionScheme()
    assertEquals(scheme.onPrimaryContainer, color("image_msg_name_0"))
    assertEquals(scheme.onPrimaryContainer, color("image_msg_time_0"))
    assertEquals(colors.onContainerAlt, color("image_msg_name_1"))
    assertEquals(colors.onContainerAlt, color("image_msg_time_1"))
    assertEquals(colors.onSuccess, color("image_msg_name_2"))
    assertEquals(colors.onContainerAlt, color("image_msg_name_3"))
    assertEquals(scheme.onSurface, color("image_msg_text_1"))
    assertEquals(12f, textStyle("image_msg_name_1").fontSize.value, 0.01f)
  }

  @Test
  fun bubbleBackgrounds_followTheDesignOrder_inBothModes() {
    listOf(
        lightDevCaptionColors() to lightDevCaptionScheme(),
        darkDevCaptionColors() to darkDevCaptionScheme(),
      )
      .forEach { (c, scheme) ->
        val order = listOf(c.containerAlt, c.success, c.warning, c.alert, c.containerAlt)
        assertEquals(
          order,
          order.indices.map { bubbleColors(MessageSide.LEFT, it, c, scheme).background },
        )
        assertEquals(
          scheme.primaryContainer,
          bubbleColors(MessageSide.RIGHT, 2, c, scheme).background,
        )
      }
  }

  // Real font metrics: legacy graphics draw every character one pixel wide.
  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun longMessage_isAtMost82PercentWide() {
    show(listOf(message("A", MessageSide.LEFT, "Để mình xem log rồi rollback nếu cần. ".repeat(4))))
    val width = rule.onRoot().getUnclippedBoundsInRoot().width
    val bubble = rule.onNodeWithTag("image_msg_0").getUnclippedBoundsInRoot().width
    assertTrue("$bubble of $width", bubble <= width * 0.82f + 1.dp && bubble > width * 0.6f)
  }

  @Test
  fun uiLabel_showsMutedOriginalUnderTheTranslation() {
    show(
      listOf(
        ImageBlock(
          listOf(RecognizedLine(1, "Save", TextBox(0, 0, 1, 1))),
          BlockType.UI,
          translation = "Lưu",
        )
      )
    )
    rule.onNodeWithTag("image_ui_0").assertTextEquals("Lưu")
    rule.onNodeWithTag("image_ui_original_0").assertTextEquals("Save")
    assertEquals(14f, textStyle("image_ui_0").fontSize.value, 0.01f)
    assertEquals(12f, textStyle("image_ui_original_0").fontSize.value, 0.01f)
    assertEquals(lightDevCaptionScheme().onSurfaceVariant, color("image_ui_original_0"))
  }

  @Test
  fun code_isKeptByteForByte() {
    val code = "kubectl  apply -f worker.yaml\n\tkubectl rollout status deploy/worker"
    show(
      listOf(
        ImageBlock(
          code.split("\n").mapIndexed { i, it ->
            RecognizedLine(i + 1, it, TextBox(0, i, 1, i + 1))
          },
          BlockType.CODE,
          translation = "áp dụng worker",
        )
      )
    )
    rule.onNodeWithTag("image_code_0").assertTextEquals(code)
    assertScrollsHorizontally("image_code_0")
  }
}
