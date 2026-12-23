package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.data.fake.FakeOverlayLoader
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.MessageInfo
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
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
class ImagePieceSheetTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()
  private val original = "Yes, but /api/v2/status is failing."
  private val translation = "Rồi, nhưng /api/v2/status đang lỗi."

  private fun line(text: String) = RecognizedLine(1, text, TextBox(40, 40, 1000, 120))

  private val message =
    ImageBlock(
      listOf(line(original)),
      BlockType.MESSAGE,
      translation,
      message = MessageInfo(MessageSide.RIGHT, "Alex", timeLine = line("09:16")),
    )

  private fun showContent(block: ImageBlock, fontScale: Float = 1f) =
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        DevCaptionTheme { ImagePieceContent(block) { calls += "copy" } }
      }
    }

  @Test
  fun message_showsWhoAndWhen_translationThenOriginal_andCopies() {
    showContent(message)
    rule.onNodeWithTag("image_piece_title").assertTextEquals("Alex, 09:16")
    rule.onNodeWithTag("image_piece_translation").assertTextEquals(translation)
    rule.onNodeWithTag("image_piece_original").assertTextEquals(original)
    val top = rule.onNodeWithTag("image_piece_translation").getUnclippedBoundsInRoot()
    val bottom = rule.onNodeWithTag("image_piece_original").getUnclippedBoundsInRoot()
    assertTrue(top.bottom <= bottom.top)
    rule
      .onNodeWithText("Sao chép đoạn này")
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertEquals(listOf("copy"), calls)
  }

  @Test
  fun otherBlocks_haveNoTitle() {
    showContent(message.copy(type = BlockType.PARAGRAPH, message = null))
    rule.onAllNodesWithTag("image_piece_title").assertCountEquals(0)
    rule.onNodeWithTag("image_piece_translation").assertIsDisplayed()
  }

  @Test
  fun longTextAndBigFont_copyStaysReachable() {
    showContent(message.copy(translation = "rất dài ".repeat(200)), fontScale = 2f)
    rule.onNodeWithTag("image_piece_copy").performScrollTo().assertIsDisplayed().performClick()
    assertEquals(listOf("copy"), calls)
  }

  @Test
  fun tappingAPieceOpensTheSheet_andCopyingClosesIt() {
    val result =
      ImageTranslation(
        listOf(message),
        source = TranslationSource.OPENROUTER,
        direction = Direction.EN_VI,
      )
    val content = runBlocking { FakeOverlayLoader().load(ImageRef("x"), result) }
    val state =
      mutableStateOf(
        ImageUiState(
          step = ImageStep.Done,
          result = result,
          view = ImageView.Overlay,
          overlay = content,
        )
      )
    val snackbar = SnackbarHostState()
    rule.setContent {
      DevCaptionTheme {
        ImageScreen(
          state = state.value,
          snackbarHostState = snackbar,
          onCancel = {},
          onCopy = {},
          onPickAnother = {},
          onPieceTap = { state.value = state.value.copy(selectedPiece = it) },
          onPieceClose = { state.value = state.value.copy(selectedPiece = null) },
          onPieceCopy = { calls += "copy ${state.value.selectedBlock?.translation}" },
        )
      }
    }
    rule
      .onNodeWithText("Chạm vào một đoạn để xem chữ gốc. Chụm hai ngón để phóng to.")
      .performScrollTo()
      .assertIsDisplayed()
    rule.onAllNodesWithTag("image_piece_pair").assertCountEquals(0)
    rule.onNodeWithTag("image_piece_0").performScrollTo().performClick()
    // The sheet is its own window, so the flows need its tags as resource ids.
    rule
      .onNodeWithTag("image_piece_pair")
      .assertIsDisplayed()
      .assert(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true))
    rule.onNodeWithTag("image_piece_original").assertTextEquals(original)
    // Not a tap: legacy graphics cannot hit-test the sheet's rounded top corners.
    rule.onNodeWithTag("image_piece_copy").performSemanticsAction(SemanticsActions.OnClick)
    rule.waitForIdle()
    assertEquals(listOf("copy $translation"), calls)
    rule.onAllNodesWithTag("image_piece_pair").assertCountEquals(0)
  }
}
