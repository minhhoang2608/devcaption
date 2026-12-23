package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
  fun tapSelectsThePiece_andItsActionIsNamed() {
    show(simple())
    val piece = rule.onNodeWithTag("image_piece_0")
    val click = piece.fetchSemanticsNode().config[SemanticsActions.OnClick]
    assertEquals("Xem chữ gốc", click.label)
    piece.performClick()
    assertEquals(0, selected.value)
  }

  /** A tall picture on a page, with one piece in its middle. */
  private fun showOnPage(boxes: List<TextBox> = listOf(TextBox(400, 330, 600, 390))): ScrollState {
    val scroll = ScrollState(0)
    val translation =
      ImageTranslation(
        boxes.mapIndexed { i, box ->
          // Short text: it fits the box, so the piece keeps the box geometry these gestures
          // measure.
          ImageBlock(listOf(RecognizedLine(i + 1, original, box)), translation = "OK")
        },
        source = TranslationSource.OPENROUTER,
        direction = Direction.EN_VI,
      )
    val content = runBlocking { FakeOverlayLoader().load(ImageRef("x"), translation) }!!
    rule.setContent {
      DevCaptionTheme {
        Column(Modifier.verticalScroll(scroll)) {
          ImageOverlayView(content, null, onPieceTap = { selected.value = it })
          Spacer(Modifier.height(1000.dp))
        }
      }
    }
    return scroll
  }

  private fun pieceBounds(index: Int = 0) =
    rule.onNodeWithTag("image_piece_$index").fetchSemanticsNode().boundsInRoot

  @Test
  fun oneFingerScrollsThePage_whenThePictureIsNotZoomed() {
    val scroll = showOnPage()
    rule.onNodeWithTag("image_overlay").performTouchInput { swipeUp() }
    rule.waitForIdle()
    assertTrue(scroll.value > 0)
    assertNull(selected.value)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun twoFingersZoom_thenOneFingerMovesThePicture() {
    val scroll = showOnPage()
    val before = pieceBounds()
    rule.onNodeWithTag("image_overlay").performTouchInput {
      pinch(
        start0 = center - Offset(20f, 0f),
        end0 = center - Offset(60f, 0f),
        start1 = center + Offset(20f, 0f),
        end1 = center + Offset(60f, 0f),
      )
    }
    rule.waitForIdle()
    val zoomed = pieceBounds()
    assertTrue("$before $zoomed", zoomed.width > before.width * 1.5f)
    rule.onNodeWithTag("image_overlay").performTouchInput {
      swipe(center, center - Offset(0f, 50f))
    }
    rule.waitForIdle()
    assertTrue(pieceBounds().top < zoomed.top)
    assertEquals(0, scroll.value)
    assertNull(selected.value)
  }

  @Test
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun twoFingersOnTwoPieces_zoom_andSelectNothing() {
    showOnPage(listOf(TextBox(100, 330, 400, 390), TextBox(600, 330, 900, 390)))
    val left = pieceBounds(0)
    val right = pieceBounds(1)
    assertTrue("$left $right", left.right < right.left)
    val origin = rule.onNodeWithTag("image_overlay").fetchSemanticsNode().boundsInRoot.topLeft
    rule.onNodeWithTag("image_overlay").performTouchInput {
      pinch(
        start0 = left.center - origin,
        end0 = left.center - origin - Offset(40f, 0f),
        start1 = right.center - origin,
        end1 = right.center - origin + Offset(40f, 0f),
      )
    }
    rule.waitForIdle()
    val zoomed = pieceBounds(0)
    assertTrue("$left $zoomed", zoomed.width > left.width * 1.1f)
    assertNull(selected.value)
  }

  @Test
  fun unchangedPieceDrawsNoCover_andTapSelectsIt() {
    show(
      ImageTranslation(
        listOf(
          ImageBlock(listOf(line(1, "# backend-alerts", 40)), translation = "# backend-alerts")
        ),
        source = TranslationSource.OPENROUTER,
        direction = Direction.EN_VI,
      )
    )
    rule.onNodeWithTag("image_piece_text_0").assertDoesNotExist()
    rule.onNodeWithTag("image_piece_0").performClick()
    assertEquals(0, selected.value)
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
