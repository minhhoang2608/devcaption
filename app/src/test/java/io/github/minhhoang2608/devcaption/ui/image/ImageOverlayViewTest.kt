package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.minhhoang2608.devcaption.data.fake.FakeOverlayLoader
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.domain.image.MessageInfo
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TableCell
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.domain.image.overlay.OverlayPlan
import io.github.minhhoang2608.devcaption.domain.image.overlay.PixelSource
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageOverlayViewTest {
  @get:Rule val rule = createComposeRule()

  private val selected = mutableStateOf<Int?>(null)

  private fun line(i: Int, text: String, top: Int) =
    RecognizedLine(i, text, TextBox(40, top, 1000, top + 60))

  private val original = "Your session has expired. Sign in again to continue."
  private val vi = "Phiên làm việc đã hết hạn. Đăng nhập lại để tiếp tục."

  private fun show(translation: ImageTranslation) {
    val content = runBlocking { FakeOverlayLoader().load(ImageRef("x"), translation) }!!
    rule.setContent {
      DevCaptionTheme {
        ImageOverlayView(content, selected.value, onPieceTap = { selected.value = it })
      }
    }
  }

  private fun simple() =
    ImageTranslation(
      listOf(
        ImageBlock(listOf(line(1, original, 40)), translation = vi),
        ImageBlock(listOf(line(2, "ERR_SESSION_401", 200)), type = BlockType.CODE),
      ),
      source = TranslationSource.OPENROUTER,
      direction = Direction.EN_VI,
    )

  @Test
  fun tapShowsTranslationAboveOriginal() {
    show(simple())
    rule.onNodeWithTag("image_piece_0").performClick()
    rule.onNodeWithTag("image_piece_pair").assertIsDisplayed()
    val top = rule.onNodeWithTag("image_piece_translation").getUnclippedBoundsInRoot()
    val bottom = rule.onNodeWithTag("image_piece_original").getUnclippedBoundsInRoot()
    assertTrue(top.top < bottom.top)
    rule.onNodeWithTag("image_piece_translation").assertTextEquals(vi)
    rule.onNodeWithTag("image_piece_original").assertTextEquals(original)
  }

  @Test
  fun codeBlockHasNoPiece() {
    show(simple())
    rule.onAllNodesWithTag("image_piece_1").assertCountEquals(0)
    rule.onAllNodesWithTag("image_piece_0").assertCountEquals(1)
  }

  @Test
  fun aiLayoutRendersHeadingMessageAndTableCell() {
    val ai =
      ImageTranslation(
        listOf(
          ImageBlock(listOf(line(1, "Install", 20)), BlockType.HEADING, "Cài đặt", level = 1),
          ImageBlock(
            listOf(line(2, "Is the build green?", 120)),
            BlockType.MESSAGE,
            "Build xanh chưa?",
            message = MessageInfo(MessageSide.LEFT, "A"),
          ),
          ImageBlock(
            listOf(line(3, "Name", 260)),
            BlockType.TABLE_CELL,
            "Tên",
            cell = TableCell(0, 0, 0),
          ),
        ),
        layoutKind = LayoutKind.AI,
        source = TranslationSource.OPENROUTER,
        direction = Direction.EN_VI,
      )
    show(ai)
    (0..2).forEach { rule.onNodeWithTag("image_piece_$it").assertIsDisplayed() }
  }

  @Test
  fun simpleLayoutRendersEveryLine() {
    show(simple())
    rule.onNodeWithTag("image_overlay").assertIsDisplayed()
    rule.onNodeWithTag("image_piece_0").assertIsDisplayed()
  }

  @Test
  fun pieceTextIsNeverBelowTenSpWhenImageIsShownSmall() {
    val ai =
      ImageTranslation(
        listOf(
          ImageBlock(
            listOf(RecognizedLine(1, original, TextBox(0, 0, 3600, 300))),
            translation = vi,
          )
        ),
        source = TranslationSource.OPENROUTER,
        direction = Direction.EN_VI,
      )
    val pixels =
      object : PixelSource {
        override val width = 4000
        override val height = 3000

        override fun pixel(x: Int, y: Int) = 0xFF20262B.toInt()
      }
    val plan = OverlayPlan.build(ai, pixels) { _, _, _ -> 20 }
    val content = OverlayContent(null, 4000, 3000, plan, 0xFF20262B.toInt())
    rule.setContent {
      DevCaptionTheme {
        val w = with(LocalDensity.current) { 1000.toDp() }
        ImageOverlayView(content, null, onPieceTap = {}, modifier = Modifier.width(w))
      }
    }
    val results = mutableListOf<TextLayoutResult>()
    rule.onNodeWithTag("image_piece_text_0", useUnmergedTree = true).performSemanticsAction(
      SemanticsActions.GetTextLayoutResult
    ) {
      it(results)
    }
    assertTrue(results.single().layoutInput.style.fontSize.value >= 10f)
  }
}
