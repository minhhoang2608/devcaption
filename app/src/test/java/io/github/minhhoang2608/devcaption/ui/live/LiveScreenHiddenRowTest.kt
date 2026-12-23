package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveCaptionItem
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
class LiveScreenHiddenRowTest {
  @get:Rule val rule = createComposeRule()

  private val saved = mutableListOf<List<Any>>()

  private val state =
    LiveUiState(
      listen = ListenState.Listening,
      captionItems =
        listOf(
          LiveCaptionItem.Card(Caption(1, 0, "Hello", "Xin chào", CaptionSource.Online, false)),
          LiveCaptionItem.Hidden(speakerIndex = 1, connection = 2, firstCaptionId = 2),
        ),
    )

  private fun show() =
    rule.setContent {
      DevCaptionTheme {
        LiveScreen(
          state,
          {},
          {},
          {},
          onHiddenEdited = { i, c, n, me -> saved += listOf(i, c, n, me) },
        )
      }
    }

  @Test
  fun tapOpensDialog_withTheSwitchOn_evenWithoutIsMe() {
    show()
    rule.onNodeWithTag("caption_hidden_own").performClick()
    rule.onNodeWithText("Đổi tên Người 2").assertIsDisplayed()
    rule.onNodeWithTag("speaker_me_switch").assertIsOn()
  }

  @Test
  fun saveWithSwitchOff_callsOnHiddenEdited() {
    show()
    rule.onNodeWithTag("caption_hidden_own").performClick()
    rule.onNodeWithTag("speaker_me_switch").performClick()
    rule.onNodeWithTag("speaker_save").performClick()
    assertEquals(listOf(listOf<Any>(1, 2, "", false)), saved)
    rule.onNodeWithTag("speaker_dialog").assertDoesNotExist()
  }

  @Test
  fun cancel_leavesEverythingAlone() {
    show()
    rule.onNodeWithTag("caption_hidden_own").performClick()
    rule.onNodeWithTag("speaker_cancel").performClick()
    assertTrue(saved.isEmpty())
    rule.onNodeWithTag("speaker_dialog").assertDoesNotExist()
    rule.onNodeWithTag("caption_hidden_own").assertIsDisplayed()
  }
}
