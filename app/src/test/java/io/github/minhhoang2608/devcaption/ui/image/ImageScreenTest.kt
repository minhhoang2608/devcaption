package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.domain.image.MessageInfo
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageScreenTest {
  @get:Rule val rule = createComposeRule()

  private val calls = mutableListOf<String>()
  private val state = mutableStateOf(ImageUiState())
  private val snackbar = SnackbarHostState()

  private val done =
    ImageUiState(
      step = ImageStep.Done,
      result =
        ImageTranslation(
          listOf(
            block("Your session has expired.", "Phiên đăng nhập đã hết hạn."),
            block("ERR_SESSION_401", "ERR_SESSION_401"),
          ),
          source = TranslationSource.OPENROUTER,
          direction = Direction.EN_VI,
        ),
      usage = UsageToday(3, 97),
    )

  private fun block(src: String, vi: String) =
    ImageBlock(listOf(RecognizedLine(1, src, TextBox(0, 0, 1, 1))), translation = vi)

  private fun show() =
    rule.setContent {
      DevCaptionTheme {
        ImageScreen(
          state = state.value,
          snackbarHostState = snackbar,
          onCancel = { calls += "cancel" },
          onViewChange = { calls += "view:$it" },
          onCopy = { calls += "copy" },
          onPickAnother = { calls += "pick" },
          onConsent = { calls += "consent:$it" },
        )
      }
    }

  @Test
  fun readingShowsStepAndCancel() {
    show()
    rule.onNodeWithText("Đang đọc chữ…").assertIsDisplayed()
    rule.onNodeWithText("Huỷ").assertIsDisplayed().performClick()
    assertEquals(listOf("cancel"), calls)
  }

  @Test
  fun layoutingShowsStep() {
    state.value = ImageUiState(step = ImageStep.Layouting)
    show()
    rule.onNodeWithText("Đang dựng bố cục…").assertIsDisplayed()
    rule.onNodeWithTag("image_cancel").assertIsDisplayed()
  }

  @Test
  fun translatingShowsStep() {
    state.value = ImageUiState(step = ImageStep.Translating)
    show()
    rule.onNodeWithText("Đang dịch…").assertIsDisplayed()
    rule.onNodeWithTag("image_cancel").assertIsDisplayed()
  }

  @Test
  fun doneShowsResult() {
    state.value = done
    show()
    rule.onNodeWithText("Phiên đăng nhập đã hết hạn.").assertIsDisplayed()
    rule.onNodeWithText("ERR_SESSION_401").assertIsDisplayed()
    rule.onNodeWithText("Bố cục đơn giản").assertIsDisplayed()
    rule.onNodeWithText("OpenRouter · free").assertIsDisplayed()
    rule.onNodeWithText("Theo bố cục").assertIsDisplayed()
    rule.onNodeWithText("Hôm nay: 3 lượt").assertIsDisplayed()
  }

  @Test
  fun copyAndPickAnotherInvokeCallbacks() {
    state.value = done
    show()
    rule.onNodeWithText("Sao chép").performScrollTo().performClick()
    rule.onNodeWithText("Ảnh khác").performScrollTo().performClick()
    assertEquals(listOf("copy", "pick"), calls)
  }

  @Test
  fun actionsAreRightBelowTheContent_inBothViews() {
    state.value = done
    show()
    fun gap(): Dp {
      val card = rule.onNodeWithTag("image_result_card").getUnclippedBoundsInRoot()
      val copy = rule.onNodeWithTag("image_copy").getUnclippedBoundsInRoot()
      val other = rule.onNodeWithTag("image_other").getUnclippedBoundsInRoot()
      assertEquals(copy.top, other.top)
      assertEquals(copy.bottom, other.bottom)
      return copy.top - card.bottom
    }
    rule.onNodeWithTag("image_copy").assertHeightIsAtLeast(48.dp)
    assertEquals(12f, gap().value, 1f)
    state.value = done.copy(view = ImageView.Overlay)
    assertEquals(12f, gap().value, 1f)
  }

  @Test
  fun bigFont_actionsStayReachable() {
    state.value = done
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme {
          ImageScreen(
            state = state.value,
            snackbarHostState = snackbar,
            onCancel = {},
            onCopy = { calls += "copy" },
            onPickAnother = { calls += "pick" },
          )
        }
      }
    }
    rule.onNodeWithTag("image_copy").performScrollTo().assertIsDisplayed().performClick()
    rule.onNodeWithTag("image_other").performScrollTo().assertIsDisplayed().performClick()
    assertEquals(listOf("copy", "pick"), calls)
  }

  @Test
  fun noTextShowsMessageAndPick() {
    state.value = ImageUiState(step = ImageStep.NoText)
    show()
    rule.onNodeWithText("Không tìm thấy chữ trong ảnh.").assertIsDisplayed()
    rule.onNodeWithText("Thử ảnh rõ hơn hoặc chụp gần hơn.").assertIsDisplayed()
    rule.onAllNodesWithTag("image_progress").assertCountEquals(0)
    rule.onNodeWithTag("image_pick_other").assertHeightIsAtLeast(48.dp)
    rule.onNodeWithText("Chọn ảnh khác").performClick()
    assertEquals(listOf("pick"), calls)
  }

  @Test
  fun openFailedShowsMessage() {
    state.value = ImageUiState(step = ImageStep.OpenFailed)
    show()
    rule.onNodeWithText("Không mở được ảnh này.").assertIsDisplayed()
    rule.onNodeWithTag("image_pick_other").assertIsDisplayed()
  }

  private fun msg(sender: String, side: MessageSide, vi: String, time: String? = null) =
    ImageBlock(
      listOf(RecognizedLine(1, "en", TextBox(0, 0, 1, 1))),
      type = BlockType.MESSAGE,
      translation = vi,
      message =
        MessageInfo(
          side,
          sender,
          timeLine = time?.let { RecognizedLine(2, it, TextBox(0, 0, 1, 1)) },
        ),
    )

  private fun showSimple(vararg blocks: ImageBlock) {
    state.value =
      done.copy(
        result = done.result!!.copy(blocks = blocks.toList(), layoutKind = LayoutKind.SIMPLE)
      )
    show()
  }

  private fun showBlocks(vararg blocks: ImageBlock) =
    rule.setContent {
      DevCaptionTheme {
        androidx.compose.foundation.layout.Column { LayoutBlocks(blocks.toList()) }
      }
    }

  private fun bounds(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

  @Test
  fun simpleLayoutShowsMessagesAsBubbles() {
    showBlocks(
      block("#general", "#general"),
      msg("Lan", MessageSide.LEFT, "Chào cả nhà", "10:02 AM"),
      msg("Minh", MessageSide.LEFT, "Chào Lan"),
    )
    rule.onNodeWithTag("image_msg_time_1").assertIsDisplayed().assertTextEquals("10:02 AM")
    rule.onAllNodesWithText("10:02 AM").assertCountEquals(1)
    rule.onAllNodesWithTag("image_msg_time_2").assertCountEquals(0)
    assertEquals(0.dp, bounds("image_msg_1").left)
    assertEquals(0.dp, bounds("image_msg_2").left)
    rule.onNodeWithTag("image_msg_name_1").assertIsDisplayed()
    rule.onNodeWithTag("image_msg_name_2").assertIsDisplayed()
    rule.onNodeWithText("Chào cả nhà").assertIsDisplayed()
    rule.onNodeWithText("Chào Lan").assertIsDisplayed()
    rule.onAllNodesWithTag("image_block_1").assertCountEquals(0)
    rule.onAllNodesWithTag("image_block_2").assertCountEquals(0)
    rule.onAllNodesWithText("Lan").assertCountEquals(1)
  }

  @Test
  fun simpleLayoutUnnamedSides() {
    showSimple(
      msg("Người A", MessageSide.LEFT, "một"),
      msg("Tôi", MessageSide.RIGHT, "hai"),
      msg("Người A", MessageSide.LEFT, "ba"),
    )
    val card = bounds("image_result_card")
    assertEquals(16f, (bounds("image_msg_0").left - card.left).value, 1f)
    assertEquals(16f, (card.right - bounds("image_msg_1").right).value, 1f)
    assertEquals(16f, (bounds("image_msg_2").left - card.left).value, 1f)
  }

  @Test
  fun simpleLayoutNonChatUnchanged() {
    showSimple(
      block("Your session has expired.", "Phiên đã hết hạn."),
      ImageBlock(
        listOf(RecognizedLine(1, "ERR_1", TextBox(0, 0, 1, 1))),
        type = BlockType.CODE,
        translation = "ERR_1",
      ),
    )
    rule.onNodeWithTag("image_block_0").assertIsDisplayed()
    rule.onNodeWithTag("image_code_1").assertIsDisplayed()
    rule.onAllNodesWithTag("image_msg_0").assertCountEquals(0)
  }

  @Test
  fun simpleLayoutKeepsOtherBlocksInOrder() {
    showBlocks(
      block("#general", "kênh"),
      msg("Lan", MessageSide.LEFT, "tin một"),
      ImageBlock(
        listOf(RecognizedLine(1, "ls", TextBox(0, 0, 1, 1))),
        type = BlockType.CODE,
        translation = "ls -la",
      ),
      msg("Minh", MessageSide.LEFT, "tin hai"),
    )
    fun top(tag: String) =
      rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
    val tops = listOf("image_block_0", "image_msg_1", "image_code_2", "image_msg_3").map(::top)
    assertEquals(tops.sorted(), tops)
    // Code is shown as it was read, whatever the translation says.
    rule.onNodeWithTag("image_code_2").assertTextEquals("ls")
    rule.onAllNodesWithText("Lan").assertCountEquals(1)
    rule.onAllNodesWithText("Minh").assertCountEquals(1)
  }

  @Test
  fun aiLayoutHidesSimpleLabel() {
    state.value = done.copy(result = done.result!!.copy(layoutKind = LayoutKind.AI))
    show()
    rule.onAllNodesWithTag("image_layout_label").assertCountEquals(0)
  }

  @Test
  fun simpleLayoutShowsLabel() {
    state.value = done
    show()
    rule.onNodeWithText("Bố cục đơn giản").assertIsDisplayed()
  }

  @Test
  fun consentDialog_showsTextAndEqualButtons() {
    state.value = ImageUiState(showConsentDialog = true)
    show()
    rule.onNodeWithText("Gửi ảnh cho AI để dựng đúng bố cục?").assertIsDisplayed()
    rule
      .onNodeWithText("Model miễn phí có thể lưu lại ảnh. Đổi lại được trong Cài đặt.")
      .assertIsDisplayed()
    val allow = rule.onNodeWithTag("image_consent_allow").assertIsDisplayed()
    val deny = rule.onNodeWithTag("image_consent_deny").assertIsDisplayed()
    rule.onNodeWithText("Cho phép").assertIsDisplayed()
    rule.onNodeWithText("Chỉ đọc trên máy").assertIsDisplayed()
    val a = allow.fetchSemanticsNode().size
    val d = deny.fetchSemanticsNode().size
    assertEquals(a, d)
    allow.assertHeightIsAtLeast(48.dp)
    // Mockup order: "Chỉ đọc trên máy" on the left, "Cho phép" on the right.
    assertTrue(
      deny.fetchSemanticsNode().positionInRoot.x < allow.fetchSemanticsNode().positionInRoot.x
    )
    allow.performClick()
    assertEquals(listOf("consent:true"), calls)
  }

  @Test
  fun consentDialog_bigFont_bothAnswersStayReachable() {
    rule.setContent {
      DevCaptionTheme {
        CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
          ImageConsentContent { calls += "consent:$it" }
        }
      }
    }
    rule.onNodeWithTag("image_consent_deny").performScrollTo().assertIsDisplayed().performClick()
    rule.onNodeWithTag("image_consent_allow").performScrollTo().assertIsDisplayed().performClick()
    assertEquals(listOf("consent:false", "consent:true"), calls)
  }

  @Test
  fun consentDialog_exposesTestTagsAsResourceIds() {
    state.value = ImageUiState(showConsentDialog = true)
    show()
    rule
      .onNodeWithTag("image_consent_dialog")
      .assert(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true))
  }

  @Test
  fun consentDialog_denyCallsBack() {
    state.value = ImageUiState(showConsentDialog = true)
    show()
    rule.onNodeWithTag("image_consent_deny").performClick()
    assertEquals(listOf("consent:false"), calls)
  }

  @Test
  fun toggleButtonsSwitchViewAndKeepUsageBar() {
    state.value = done
    show()
    rule.onNodeWithTag("image_view_layout").assertIsSelected()
    rule.onNodeWithTag("image_view_overlay").assertIsNotSelected().performClick()
    assertEquals(listOf("view:Overlay"), calls)
    state.value = done.copy(view = ImageView.Overlay)
    rule.onNodeWithTag("image_view_overlay").assertIsSelected()
    rule.onNodeWithTag("image_overlay_progress").assertIsDisplayed()
    rule.onNodeWithText("Hôm nay: 3 lượt").assertIsDisplayed()
  }
}
