package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.ui.theme.DarkSpeakerPalette
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LightSpeakerPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CaptionListTest {
  @get:Rule val rule = createComposeRule()

  private var captions by mutableStateOf(emptyList<Caption>())
  private var viSp by mutableStateOf(20)
  private var enSp by mutableStateOf(14)

  private fun fin(
    id: Long,
    vi: String? = "Phụ đề $id",
    source: CaptionSource? = CaptionSource.Online,
  ) = Caption(id, 0, "Caption $id", vi, source, false)

  private fun show() =
    rule.setContent {
      DevCaptionTheme { CaptionList(captions, viSp, enSp, androidx.compose.ui.Modifier) }
    }

  private fun layout(text: String): TextLayoutResult {
    val out = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithText(text)
      .fetchSemanticsNode()
      .config
      .getOrNull(SemanticsActions.GetTextLayoutResult)
      ?.action
      ?.invoke(out)
    return out.first()
  }

  @Test
  fun interim_isItalic_isLast_andUpdatesInPlace() {
    captions = listOf(fin(1), Caption(2, 0, "Can we move the release", null, null, true))
    show()
    rule.waitForIdle()
    assertEquals(2, rule.onAllNodesWithTag("caption_item").fetchSemanticsNodes().size)
    assertEquals(FontStyle.Italic, layout("Can we move the release").layoutInput.style.fontStyle)
    captions = listOf(fin(1), Caption(2, 0, "Can we move the release to", null, null, true))
    rule.waitForIdle()
    assertEquals(2, rule.onAllNodesWithTag("caption_item").fetchSemanticsNodes().size)
    rule.onNodeWithText("Can we move the release to").assertIsDisplayed()
  }

  @Test
  fun interimDraft_showsAboveTheEnglish_italicAtTheVietnameseSize() {
    captions = listOf(Caption(1, 0, "we need to", null, null, true))
    show()
    rule.waitForIdle()
    rule.onNodeWithTag("caption_interim_draft").assertDoesNotExist()
    captions = listOf(Caption(1, 0, "we need to", "chúng ta cần", null, true, draft = true))
    rule.waitForIdle()
    rule.onNodeWithTag("caption_interim_draft").assertIsDisplayed()
    val vi = layout("chúng ta cần").layoutInput.style
    assertEquals(FontStyle.Italic, vi.fontStyle)
    assertEquals(20.sp, vi.fontSize)
    val viTop = rule.onNodeWithText("chúng ta cần").getUnclippedBoundsInRoot().top
    val enTop = rule.onNodeWithText("we need to").getUnclippedBoundsInRoot().top
    assertTrue(viTop < enTop)
  }

  @Test
  fun draftTranslation_isMutedAndItalic_untilReplaced() {
    captions = listOf(fin(1, vi = "Bản nháp", source = null).copy(draft = true))
    show()
    rule.waitForIdle()
    rule.onNodeWithTag("caption_draft").assertIsDisplayed()
    assertEquals(FontStyle.Italic, layout("Bản nháp").layoutInput.style.fontStyle)
    assertEquals(20.sp, layout("Bản nháp").layoutInput.style.fontSize)
    captions = listOf(fin(1, vi = "Bản dịch"))
    rule.waitForIdle()
    rule.onNodeWithTag("caption_draft").assertDoesNotExist()
    assertNotEquals(FontStyle.Italic, layout("Bản dịch").layoutInput.style.fontStyle)
  }

  @Test
  fun final_defaultSizes_vi20_en14() {
    captions = listOf(fin(1))
    show()
    rule.waitForIdle()
    assertEquals(20.sp, layout("Phụ đề 1").layoutInput.style.fontSize)
    assertEquals(14.sp, layout("Caption 1").layoutInput.style.fontSize)
  }

  @Test
  fun customSize_vi28_en20() {
    captions = listOf(fin(1))
    viSp = 28
    enSp = 20
    show()
    rule.waitForIdle()
    assertEquals(28.sp, layout("Phụ đề 1").layoutInput.style.fontSize)
    assertEquals(20.sp, layout("Caption 1").layoutInput.style.fontSize)
  }

  @Test
  fun maxSize_vi32_en22_notOverriddenByThemeBody() {
    captions = listOf(fin(1))
    viSp = 32
    enSp = 22
    show()
    rule.waitForIdle()
    assertEquals(32.sp, layout("Phụ đề 1").layoutInput.style.fontSize)
    assertEquals(22.sp, layout("Caption 1").layoutInput.style.fontSize)
  }

  @Test
  fun pending_showsEnglishOnly() {
    captions = listOf(fin(1, vi = null, source = null))
    show()
    rule.onNodeWithText("Caption 1").assertIsDisplayed()
    rule.onNodeWithText("Phụ đề 1").assertDoesNotExist()
  }

  @Test
  fun atBottom_newCaption_scrollsToIt_noLatestButton() {
    captions = (1L..30L).map { fin(it) }
    show()
    rule.waitForIdle()
    captions = captions + fin(31)
    rule.waitForIdle()
    rule.onNodeWithText("Phụ đề 31").assertIsDisplayed()
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
  }

  @Test
  fun scrolledUp_newCaption_doesNotMove_showsLatest_tapScrollsAndHides() {
    captions = (1L..30L).map { fin(it) }
    show()
    rule.waitForIdle()
    rule.onRoot().performTouchInput { swipeDown() }
    rule.waitForIdle()
    rule.waitForIdle()
    captions = captions + fin(31)
    rule.waitForIdle()
    rule.onNodeWithText("Phụ đề 31").assertDoesNotExist()
    rule.onNodeWithTag("live_latest_button").assertIsDisplayed()
    rule.onNodeWithText("Mới nhất").performClick()
    rule.waitForIdle()
    rule.onNodeWithText("Phụ đề 31").assertIsDisplayed()
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
  }

  @Test
  fun offlineCaption_showsSourceLabel_onlineDoesNot() {
    captions =
      listOf(fin(1, source = CaptionSource.Offline), fin(2), Caption(3, 0, "x", null, null, true))
    show()
    rule.waitForIdle()
    assertEquals(1, rule.onAllNodesWithTag("caption_source_offline").fetchSemanticsNodes().size)
    rule.onNodeWithText("offline").assertIsDisplayed()
    rule.onNodeWithText("online").assertDoesNotExist()
  }

  @Test
  fun offlineCaption_withLatencyLine_saysOfflineOnce() {
    captions = listOf(fin(1, source = CaptionSource.Offline).copy(latencyMs = 500))
    rule.setContent { DevCaptionTheme { CaptionList(captions, viSp, enSp, showLatency = true) } }
    rule.waitForIdle()
    rule.onNodeWithTag("caption_source_offline").assertDoesNotExist()
    rule.onNodeWithTag("caption_latency").assertTextEquals("Dịch sau 0,5 giây · offline")
  }

  @Test
  fun offlineCaption_latencySwitchedOff_keepsTheOfflineLine() {
    captions = listOf(fin(1, source = CaptionSource.Offline).copy(latencyMs = 500))
    rule.setContent { DevCaptionTheme { CaptionList(captions, viSp, enSp, showLatency = false) } }
    rule.waitForIdle()
    rule.onNodeWithTag("caption_source_offline").assertIsDisplayed()
    rule.onNodeWithTag("caption_latency").assertDoesNotExist()
  }

  @Test
  fun speakerLabel_isStable_acrossManyCaptions() {
    val list =
      mutableListOf(Caption(1, 0, "Caption first", "Vi first", CaptionSource.Online, false))
    for (i in 2L..51L) {
      list += Caption(i, (i % 5).toInt() + 1, "Caption $i", "Vi $i", CaptionSource.Online, false)
    }
    list += Caption(52, 0, "Caption last", "Vi last", CaptionSource.Online, false)
    captions = list
    show()
    rule.waitForIdle()
    val tags = rule.onAllNodesWithTag("caption_speaker")
    val last = tags[tags.fetchSemanticsNodes().lastIndex]
    last.assertTextEquals("Người 1")
    val out = mutableListOf<TextLayoutResult>()
    last
      .fetchSemanticsNode()
      .config
      .getOrNull(SemanticsActions.GetTextLayoutResult)
      ?.action
      ?.invoke(out)
    assertEquals(LightSpeakerPalette[0], out.first().layoutInput.style.color)
  }

  @Test
  fun interim_unknownSpeaker_hasNoSpeakerLabel() {
    captions = listOf(Caption(1, 0, "Typing", null, null, true))
    show()
    rule.waitForIdle()
    assertEquals(0, rule.onAllNodesWithTag("caption_speaker").fetchSemanticsNodes().size)
    rule.onNodeWithTag("caption_interim_speaker").assertDoesNotExist()
  }

  @Test
  fun interim_knownSpeaker_showsName12spBoldInSpeakerColour() {
    captions =
      listOf(Caption(1, 1, "I can pick that up", null, null, isInterim = true, speakerKnown = true))
    show()
    rule.waitForIdle()
    val name = rule.onNodeWithTag("caption_interim_speaker")
    name.assertTextEquals("Người 2")
    val out = mutableListOf<TextLayoutResult>()
    name
      .fetchSemanticsNode()
      .config
      .getOrNull(SemanticsActions.GetTextLayoutResult)
      ?.action
      ?.invoke(out)
    val style = out.first().layoutInput.style
    assertEquals(LightSpeakerPalette[1], style.color)
    assertEquals(12.sp, style.fontSize)
    assertEquals(FontWeight.Bold, style.fontWeight)
    assertEquals(FontStyle.Italic, layout("I can pick that up").layoutInput.style.fontStyle)
    // The interim name is not a rename target.
    assertEquals(0, rule.onAllNodesWithTag("caption_speaker").fetchSemanticsNodes().size)
  }

  @Test
  fun darkTheme_usesDarkSpeakerPalette() {
    captions = listOf(Caption(1, 2, "Hello", "Xin chào", CaptionSource.Online, false))
    rule.setContent { DevCaptionTheme(darkTheme = true) { CaptionList(captions, 20, 14) } }
    rule.waitForIdle()
    val out = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithTag("caption_speaker")
      .fetchSemanticsNode()
      .config
      .getOrNull(SemanticsActions.GetTextLayoutResult)
      ?.action
      ?.invoke(out)
    assertEquals(DarkSpeakerPalette[2], out.first().layoutInput.style.color)
  }

  @Test
  fun speakerLabelResource_isVietnamese() {
    val ctx =
      androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    assertEquals(
      "Người %d",
      ctx.getString(io.github.minhhoang2608.devcaption.R.string.live_speaker_label),
    )
  }

  @Test
  fun customName_isShown_andLabelClickReportsIndex() {
    captions = listOf(fin(1))
    val clicked = mutableListOf<Int>()
    rule.setContent {
      DevCaptionTheme {
        CaptionList(
          captions,
          20,
          14,
          speakers = mapOf(0 to io.github.minhhoang2608.devcaption.domain.SpeakerInfo("Sarah")),
          onSpeakerClick = { clicked += it },
        )
      }
    }
    rule.onNodeWithText("Sarah").performClick()
    assertEquals(listOf(0), clicked)
  }

  @Test
  fun interimLine_hasNoSpeakerLabel() {
    captions = listOf(Caption(1, 0, "Can we move", null, null, true))
    rule.setContent { DevCaptionTheme { CaptionList(captions, 20, 14, onSpeakerClick = {}) } }
    assertEquals(0, rule.onAllNodesWithTag("caption_speaker").fetchSemanticsNodes().size)
  }

  private fun bottomOf(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot().bottom

  private fun listBottom() = rule.onRoot().getUnclippedBoundsInRoot().bottom

  private val longVi = List(12) { "Bản dịch dài dòng $it" }.joinToString(" ")

  @Test
  fun translationLengthensLastCard_listStaysPinnedToBottom() {
    captions = (1L..30L).map { fin(it) } + fin(31, vi = null, source = null)
    show()
    rule.waitForIdle()
    assertEquals(listBottom().value, bottomOf("Caption 31").value, 1f)
    captions = captions.dropLast(1) + fin(31, vi = longVi)
    rule.waitForIdle()
    rule.onNodeWithText(longVi).assertIsDisplayed()
    assertEquals(listBottom().value, bottomOf("Caption 31").value, 1f)
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
  }

  @Test
  fun translationLengthensCardAboveInterim_interimStaysInView() {
    captions =
      (1L..29L).map { fin(it) } +
        fin(30, vi = null, source = null) +
        Caption(31, 0, "Still typing", null, null, true)
    show()
    rule.waitForIdle()
    captions = (1L..29L).map { fin(it) } + fin(30, vi = longVi) + captions.last()
    rule.waitForIdle()
    rule.onNodeWithText("Still typing").assertIsDisplayed()
    assertEquals(listBottom().value, bottomOf("Still typing").value, 1f)
  }

  @Test
  fun interimGrowing_followsWithoutLatestButton() {
    captions = (1L..30L).map { fin(it) } + Caption(31, 0, "Word", null, null, true)
    show()
    rule.waitForIdle()
    var text = "Word"
    repeat(20) {
      text += " word$it"
      captions = captions.dropLast(1) + Caption(31, 0, text, null, null, true)
      rule.mainClock.advanceTimeBy(100)
    }
    rule.waitForIdle()
    rule.onNodeWithText(text).assertIsDisplayed()
    assertEquals(listBottom().value, bottomOf(text).value, 1f)
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
  }

  @Test
  fun speakerBar_keepsItsSpace_textStartsAfterIt_knownOrNot() {
    captions = listOf(fin(1), Caption(2, 0, "Typing", null, null, true))
    show()
    rule.waitForIdle()
    val items = rule.onAllNodesWithTag("caption_item")
    // The text starts after the 4 dp bar and a 10 dp gap, as before.
    val row = items[0].getUnclippedBoundsInRoot()
    val label = rule.onNodeWithTag("caption_speaker").getUnclippedBoundsInRoot()
    assertEquals(14f, (label.left - row.left).value, 0.5f)
    // An interim line with an unknown speaker keeps the bar's space, so its text does not shift.
    val interim = items[1].getUnclippedBoundsInRoot()
    val typing = rule.onNodeWithText("Typing").getUnclippedBoundsInRoot()
    assertEquals(14f, (typing.left - interim.left).value, 0.5f)
  }
}
