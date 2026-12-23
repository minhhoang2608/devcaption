package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.ui.theme.DarkSpeakerPalette
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.LightSpeakerPalette
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
    assertEquals(16.sp, layout("we need to").layoutInput.style.fontSize)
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
    assertEquals(22.sp, layout("Bản nháp").layoutInput.style.fontSize)
    captions = listOf(fin(1, vi = "Bản dịch"))
    rule.waitForIdle()
    rule.onNodeWithTag("caption_draft").assertDoesNotExist()
    assertNotEquals(FontStyle.Italic, layout("Bản dịch").layoutInput.style.fontStyle)
  }

  private fun checkSizes(vi: Int, en: Int) {
    captions = listOf(fin(1), fin(2), Caption(3, 0, "Typing", null, null, true))
    viSp = vi
    enSp = en
    show()
    rule.waitForIdle()
    assertEquals(vi.sp, layout("Phụ đề 1").layoutInput.style.fontSize)
    assertEquals((vi + 2).sp, layout("Phụ đề 2").layoutInput.style.fontSize)
    assertEquals(en.sp, layout("Caption 1").layoutInput.style.fontSize)
    assertEquals(en.sp, layout("Caption 2").layoutInput.style.fontSize)
  }

  @Test fun defaultSizes_vi20_en14_newest22() = checkSizes(20, 14)

  @Test fun customSizes_vi28_en20_newest30() = checkSizes(28, 20)

  @Test fun maxSizes_vi32_en22_newest34_notOverriddenByThemeBody() = checkSizes(32, 22)

  @Test
  fun newCaption_takesTheCard_andTheOneBeforeGoesBackToTheListSize() {
    captions = listOf(fin(1))
    show()
    assertEquals(22.sp, layout("Phụ đề 1").layoutInput.style.fontSize)
    captions = captions + fin(2)
    rule.waitForIdle()
    assertEquals(20.sp, layout("Phụ đề 1").layoutInput.style.fontSize)
    assertEquals(22.sp, layout("Phụ đề 2").layoutInput.style.fontSize)
    rule.onNodeWithTag("caption_newest").assert(hasAnyDescendant(hasText("Phụ đề 2")))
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

  /** The scroll action that TalkBack uses. A negative [y] goes back to earlier captions. */
  private fun scrollByAction(y: Float) {
    rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, y) }
  }

  private fun scrollPosition(): Float =
    rule
      .onNode(hasScrollAction())
      .fetchSemanticsNode()
      .config[SemanticsProperties.VerticalScrollAxisRange]
      .value()

  /** New captions leave the list where it is, until "Mới nhất" is tapped. */
  private fun checkStaysThenFollowsAgain() {
    rule.waitForIdle()
    rule.onNodeWithTag("live_latest_button").assertIsDisplayed()
    val position = scrollPosition()
    val next = captions.last().id + 1
    for (id in next..next + 2) {
      captions = captions + fin(id)
      rule.waitForIdle()
      assertEquals(position, scrollPosition(), 0f)
    }
    rule.onNodeWithTag("live_latest_button").assertIsDisplayed()
    rule.onNodeWithText("Mới nhất").performClick()
    rule.waitForIdle()
    rule.onNodeWithText("Phụ đề ${next + 2}").assertIsDisplayed()
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
    captions = captions + fin(next + 3)
    rule.waitForIdle()
    rule.onNodeWithText("Phụ đề ${next + 3}").assertIsDisplayed()
  }

  @Test
  fun scrolledUpByTheSemanticsAction_newCaptionsDoNotMoveTheList() {
    captions = (1L..30L).map { fin(it) }
    show()
    rule.waitForIdle()
    scrollByAction(-600f)
    checkStaysThenFollowsAgain()
  }

  @Test
  fun scrolledBackToTheEndByTheSemanticsAction_followsAgain() {
    captions = (1L..30L).map { fin(it) }
    show()
    rule.waitForIdle()
    scrollByAction(-600f)
    rule.waitForIdle()
    rule.onNodeWithTag("live_latest_button").assertIsDisplayed()
    scrollByAction(5_000f)
    rule.waitForIdle()
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
    captions = captions + fin(31)
    rule.waitForIdle()
    rule.onNodeWithText("Phụ đề 31").assertIsDisplayed()
  }

  @Test
  fun semanticsScroll_duringTheFollowAnimation_isNotCancelledByTheNextCaption() {
    captions = (1L..30L).map { fin(it) }
    show()
    rule.waitForIdle()
    rule.mainClock.autoAdvance = false
    val before = scrollPosition()
    captions = captions + fin(31)
    rule.waitForIdle()
    rule.mainClock.advanceTimeUntil { scrollPosition() > before }
    // The follow animation is still running.
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
    assertTrue(lastItemBottom() > listBottom() || !hasCaption("Phụ đề 31"))
    scrollByAction(-600f)
    captions = captions + fin(32)
    rule.waitForIdle()
    rule.mainClock.autoAdvance = true
    checkStaysThenFollowsAgain()
  }

  private fun hasCaption(text: String) =
    rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

  @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
  @Test
  fun scrolledUpByTheKeyboard_newCaptionsDoNotMoveTheList() {
    captions = (1L..30L).map { fin(it) }
    // Names take the focus only while the device is not in touch mode.
    val keyboard =
      object : InputModeManager {
        override val inputMode = InputMode.Keyboard

        override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
      }
    rule.setContent {
      CompositionLocalProvider(LocalInputModeManager provides keyboard) {
        DevCaptionTheme { CaptionList(captions, 20, 14, onSpeakerClick = {}) }
      }
    }
    rule.waitForIdle()
    val names = rule.onAllNodesWithTag("caption_speaker")
    val name = names[names.fetchSemanticsNodes().lastIndex]
    name.performSemanticsAction(SemanticsActions.RequestFocus)
    name.assertIsFocused()
    name.performKeyInput { pressKey(Key.PageUp) }
    checkStaysThenFollowsAgain()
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
  fun interim_knownSpeaker_showsName13spBoldInSpeakerColour() {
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
    assertEquals(13.sp, style.fontSize)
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

  private fun lastItemBottom(): Dp {
    val items = rule.onAllNodesWithTag("caption_item")
    return items[items.fetchSemanticsNodes().lastIndex].getUnclippedBoundsInRoot().bottom
  }

  private fun listBottom() = rule.onRoot().getUnclippedBoundsInRoot().bottom

  private val longVi = List(12) { "Bản dịch dài dòng $it" }.joinToString(" ")

  @Test
  fun translationLengthensLastCard_listStaysPinnedToBottom() {
    captions = (1L..30L).map { fin(it) } + fin(31, vi = null, source = null)
    show()
    rule.waitForIdle()
    assertEquals(listBottom().value, lastItemBottom().value, 1f)
    captions = captions.dropLast(1) + fin(31, vi = longVi)
    rule.waitForIdle()
    rule.onNodeWithText(longVi).assertIsDisplayed()
    assertEquals(listBottom().value, lastItemBottom().value, 1f)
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
  fun texts_startAtTheSamePlace_newestEarlierAndInterim() {
    captions = listOf(fin(1), fin(2), Caption(3, 0, "Typing", null, null, true))
    show()
    rule.waitForIdle()
    // 12 dp, the 32 dp avatar and 12 dp, as in the mockup.
    listOf("Phụ đề 1", "Phụ đề 2", "Caption 2", "Typing").forEach {
      assertEquals(it, 56f, rule.onNodeWithText(it).getUnclippedBoundsInRoot().left.value, 0.5f)
    }
  }

  @Test
  fun avatar_showsTheFirstLetterOfTheName_orTheNumber_hiddenFromTalkBack() {
    captions = listOf(fin(1), fin(2).copy(speakerIndex = 1), fin(3).copy(speakerIndex = 2))
    val speakers = mapOf(0 to SpeakerInfo(" sarah"), 2 to SpeakerInfo("  "))
    rule.setContent { DevCaptionTheme { CaptionList(captions, 20, 14, speakers = speakers) } }
    rule.waitForIdle()
    val avatars = rule.onAllNodesWithTag("caption_avatar")
    listOf("S", "2", "3").forEachIndexed { i, text ->
      avatars[i]
        .assertTextEquals(text)
        .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
    }
    val names = rule.onAllNodesWithTag("caption_speaker")
    listOf("sarah", "Người 2", "Người 3").forEachIndexed { i, text ->
      names[i].assertTextEquals(text)
    }
  }

  @Test
  fun avatarText_keepsVietnameseLettersAndEmojiWhole() {
    assertEquals("Đ", avatarText("đức", 0))
    assertEquals("😀", avatarText("😀 Sam", 0))
    assertEquals("12", avatarText(null, 11))
  }

  @Test
  fun interimBecomesFinal_staysInPlace_thenMovesUpOnly() {
    val before = (1L..12L).map { fin(it) }
    captions = before + Caption(13, 0, "Can we move", null, null, true)
    show()
    rule.waitForIdle()
    val interim = rule.onNodeWithText("Can we move").getUnclippedBoundsInRoot()
    rule.mainClock.autoAdvance = false
    captions = before + fin(14)
    rule.waitForIdle()
    rule.mainClock.advanceTimeUntil {
      rule.onAllNodesWithTag("caption_interim").fetchSemanticsNodes().isEmpty()
    }
    var top = interim.top.value
    repeat(30) {
      // The card is there from the first frame on and never jumps down.
      val card = rule.onNodeWithTag("caption_newest").getUnclippedBoundsInRoot()
      assertTrue("frame $it: ${card.top.value} after $top", card.top.value <= top + 1f)
      assertEquals(interim.left.value, card.left.value, 0.5f)
      top = minOf(top, card.top.value)
      rule.mainClock.advanceTimeByFrame()
      rule.waitForIdle()
    }
    assertEquals(listBottom().value, lastItemBottom().value, 1f)
    rule.onNodeWithTag("live_latest_button").assertDoesNotExist()
  }

  /** Counts the lookups of each speaker: a caption row makes one every time it recomposes. */
  private class CountingSpeakers : AbstractMap<Int, SpeakerInfo>() {
    val reads = mutableMapOf<Int, Int>()
    override val entries = emptySet<Map.Entry<Int, SpeakerInfo>>()

    override fun get(key: Int): SpeakerInfo? {
      reads[key] = (reads[key] ?: 0) + 1
      return null
    }
  }

  @Test
  fun interimUpdates_doNotRecomposeTheFinishedCaptions() {
    val speakers = CountingSpeakers()
    val before = (1L..3L).map { fin(it) }
    fun interim(text: String) = Caption(4, 1, text, null, null, true, speakerKnown = true)
    captions = before + interim("Word")
    rule.setContent { DevCaptionTheme { CaptionList(captions, 20, 14, speakers = speakers) } }
    rule.waitForIdle()
    val finished = speakers.reads.getValue(0)
    val typing = speakers.reads.getValue(1)
    repeat(5) {
      captions = before + interim("Word $it")
      rule.waitForIdle()
    }
    assertEquals(finished, speakers.reads[0])
    assertEquals(typing + 5, speakers.reads[1])
  }

  @Test fun lightMode_usesTheTokens() = checkColours(dark = false)

  @Test fun darkMode_usesTheTokens() = checkColours(dark = true)

  /** ContrastTest proves that these colours reach 4.5:1 on the card and on the gradient. */
  private fun checkColours(dark: Boolean) {
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    val palette = if (dark) DarkSpeakerPalette else LightSpeakerPalette
    captions = listOf(fin(1), fin(2), Caption(3, 0, "Typing", null, null, true))
    rule.setContent { DevCaptionTheme(darkTheme = dark) { CaptionList(captions, 20, 14) } }
    rule.waitForIdle()
    fun color(text: String) = layout(text).layoutInput.style.color
    listOf("Phụ đề 1", "Phụ đề 2").forEach { assertEquals(scheme.onSurface, color(it)) }
    listOf("Caption 1", "Caption 2", "Typing").forEach {
      assertEquals(scheme.onSurfaceVariant, color(it))
    }
    listOf("caption_speaker" to palette[0], "caption_avatar" to scheme.surface).forEach {
      (tag, expected) ->
      val out = mutableListOf<TextLayoutResult>()
      val node = rule.onAllNodesWithTag(tag)[0].fetchSemanticsNode()
      node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
      assertEquals(tag, expected, out.first().layoutInput.style.color)
    }
  }

  @Test
  @Config(qualifiers = "w360dp-h800dp")
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  fun doubleFont_atTheLargestSize_cutsNoWords_andScrolls() {
    captions = (1L..6L).map { fin(it, vi = "Bản triển khai trên staging vẫn còn hai lỗi $it") }
    rule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
        DevCaptionTheme { CaptionList(captions, 32, 22) }
      }
    }
    rule.waitForIdle()
    assertEquals(listBottom().value, lastItemBottom().value, 1f)
    val newest = layout("Bản triển khai trên staging vẫn còn hai lỗi 6")
    assertFalse(newest.multiParagraph.didExceedMaxLines)
    assertTrue(newest.multiParagraph.minIntrinsicWidth <= newest.size.width + 1f)
    // The list scrolls back to the first caption.
    repeat(12) {
      rule.onRoot().performTouchInput { swipeDown() }
      rule.waitForIdle()
    }
    rule.onNodeWithText("Bản triển khai trên staging vẫn còn hai lỗi 1").assertIsDisplayed()
  }
}
