package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class ImageTopBarTest {
  @get:Rule val rule = createComposeRule()

  private var swaps = 0
  private val onSwap: () -> Unit = { swaps++ }
  private val done =
    ImageUiState(
      step = ImageStep.Done,
      result =
        ImageTranslation(
          emptyList(),
          source = TranslationSource.MLKIT,
          direction = Direction.VI_EN,
        ),
      direction = Direction.VI_EN,
    )

  @Test
  fun result_showsSourceAndSwap_andSwapIsOffWhileTranslatingAgain() {
    val state = mutableStateOf(done)
    rule.setContent { DevCaptionTheme { Row { ImageTopBarActions(state.value.topBar(onSwap)!!) } } }
    rule.onNodeWithTag("image_source").assertIsDisplayed().assertTextEquals("ML Kit · offline")
    val swap = rule.onNodeWithContentDescription("Đổi chiều dịch").assertIsEnabled()
    val touch = swap.fetchSemanticsNode().touchBoundsInRoot
    val min = 48 * rule.density.density
    assertTrue(touch.width >= min && touch.height >= min)
    swap.performClick()
    assertEquals(1, swaps)

    state.value = done.copy(step = ImageStep.Translating, direction = Direction.EN_VI)
    rule.onNodeWithTag("image_swap").assertIsNotEnabled()
    rule.onAllNodesWithTag("image_source").assertCountEquals(0)

    // A failed swap can be tried again.
    state.value = done.copy(step = ImageStep.Failed)
    rule.onNodeWithTag("image_swap").assertIsEnabled()
  }

  @Test
  fun withoutResult_thereIsNothingToSwap() {
    assertNull(ImageUiState(step = ImageStep.Reading).topBar(onSwap))
    assertNull(ImageUiState(step = ImageStep.NoText).topBar(onSwap))
  }

  @Test
  fun chipLeavesTheTopBar_whenThereIsNoRoom() {
    assertTrue(sourceFitsTopBar(360, 1f))
    assertTrue(sourceFitsTopBar(390, 1.15f))
    assertFalse(sourceFitsTopBar(320, 1f))
    assertFalse(sourceFitsTopBar(412, 2f))
  }
}
