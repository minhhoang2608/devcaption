package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.data.fake.FakeRateLimiter
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionBatch
import io.github.minhhoang2608.devcaption.domain.CaptionQueue
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.LiveContext
import io.github.minhhoang2608.devcaption.domain.LiveSentence
import io.github.minhhoang2608.devcaption.domain.LiveSession
import io.github.minhhoang2608.devcaption.domain.LiveSource
import io.github.minhhoang2608.devcaption.domain.LiveTranslation
import io.github.minhhoang2608.devcaption.domain.LiveTranslator
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SpeechEvent
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionScheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The caption label opens the speaker dialog; the directory is the real in-memory one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpeakerRenameTest {
  @get:Rule val rule = createComposeRule()

  private val dir = FakeSpeakerDirectory(SpeakerLabels("Người %d"))
  private var all by mutableStateOf(emptyList<Caption>())
  private var tick by mutableStateOf(0)

  private fun fin(id: Long, speaker: Int) =
    Caption(id, speaker, "Caption $id", "Phụ đề $id", CaptionSource.Online, false)

  private fun show() =
    rule.setContent {
      DevCaptionTheme {
        val speakers by dir.speakers.collectAsState()
        tick // recompose after directory changes
        var editing by androidx.compose.runtime.remember { mutableStateOf<Int?>(null) }
        // Same rule as LiveSession: captions of "Tôi" speakers are hidden.
        val visible = all.filter { speakers[it.speakerIndex]?.isMe != true }
        CaptionList(visible, 20, 14, speakers = speakers, onSpeakerClick = { editing = it })
        editing?.let { i ->
          SpeakerDialog(
            currentLabel = dir.displayName(i),
            initialName = speakers[i]?.name.orEmpty(),
            initialMe = speakers[i]?.isMe ?: false,
            onDismiss = { editing = null },
            onSave = { n, me ->
              dir.rename(i, n)
              dir.setMe(i, me)
              tick++
              editing = null
            },
          )
        }
      }
    }

  private fun count(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().size

  private fun saveName(label: String, name: String) {
    rule.onAllNodesWithText(label)[0].performClick()
    rule.onNodeWithTag("speaker_name_field").performTextClearance()
    if (name.isNotEmpty()) rule.onNodeWithTag("speaker_name_field").performTextInput(name)
    rule.onNodeWithTag("speaker_save").performClick()
    rule.waitForIdle()
  }

  @Test
  fun rename_updatesAllLabels_andNewCaptions() {
    all = listOf(fin(1, 0), fin(2, 0))
    show()
    saveName("Người 1", "Sarah")
    assertEquals(2, count("Sarah"))
    assertEquals(0, count("Người 1"))
    all = all + fin(3, 0)
    rule.waitForIdle()
    assertEquals(3, count("Sarah"))
  }

  @Test
  fun blankName_restoresDefault() {
    all = listOf(fin(1, 0))
    show()
    saveName("Người 1", "Sarah")
    saveName("Sarah", "   ")
    assertEquals(1, count("Người 1"))
  }

  @Test
  fun markMe_hidesSpeakerCaptions_unmarkShowsNewOnes() {
    all = listOf(fin(1, 0), fin(2, 1))
    show()
    rule.onAllNodesWithText("Người 2")[0].performClick()
    rule.onNodeWithTag("speaker_me_switch").performClick()
    rule.onNodeWithTag("speaker_save").performClick()
    rule.waitForIdle()
    assertEquals(0, count("Người 2"))
    assertEquals(1, count("Người 1"))
    dir.setMe(1, false)
    tick++
    all = all + fin(3, 1)
    rule.waitForIdle()
    // The harness filters at display time, so the earlier caption 2 shows again with the new one.
    assertEquals(2, count("Người 2"))
  }

  @Test
  fun dialog_isTitledWithTheCurrentLabel() {
    all = listOf(fin(1, 0), fin(2, 1))
    show()
    rule.onAllNodesWithText("Người 2")[0].performClick()
    rule.onNodeWithText("Đổi tên Người 2").assertIsDisplayed()
    rule.onNodeWithText("Tên").assertIsDisplayed()
    rule.onNodeWithTag("speaker_name_field").assertContentDescriptionEquals("Tên")
    rule.onNodeWithText("vd. Minh", useUnmergedTree = true).assertExists()
    rule
      .onNodeWithTag("speaker_me_switch")
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
      .assertTextEquals("Đây là tôi", "Ẩn câu của tôi khỏi phụ đề, vẫn lưu lại")
      .assertHeightIsAtLeast(48.dp)
      .assertIsOff()
    rule.onNodeWithTag("speaker_cancel").performClick()
    saveName("Người 2", "Minh")
    rule.onAllNodesWithText("Minh")[0].performClick()
    rule.onNodeWithText("Đổi tên Minh").assertIsDisplayed()
    rule.onNodeWithTag("speaker_name_field").assertTextContains("Minh")
  }

  @Test
  fun cancel_changesNothing() {
    all = listOf(fin(1, 0))
    show()
    rule.onAllNodesWithText("Người 1")[0].performClick()
    rule.onNodeWithTag("speaker_name_field").performTextInput("Sarah")
    rule.onNodeWithTag("speaker_me_switch").performClick()
    rule.onNodeWithTag("speaker_me_switch").assertIsOn()
    rule.onNodeWithTag("speaker_cancel").assertTextEquals("Huỷ").performClick()
    rule.onNodeWithTag("speaker_dialog").assertDoesNotExist()
    assertEquals(emptyMap<Int, SpeakerInfo>(), dir.speakers.value)
    assertEquals(1, count("Người 1"))
  }

  /** The real caption session behind the real screen. */
  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun markMe_hidesTheCaptions_butTheSessionKeepsThem() {
    val scope = TestScope(UnconfinedTestDispatcher())
    val events = MutableSharedFlow<SpeechEvent>()
    val translator =
      object : LiveTranslator {
        override suspend fun translate(batch: CaptionBatch, context: LiveContext) =
          LiveTranslation(batch.sentences.map { LiveSentence(it, "vi:$it") }, LiveSource.Online)
      }
    val session =
      LiveSession(
        events,
        translator,
        CaptionQueue(FakeRateLimiter()),
        scope.backgroundScope,
        dir,
        nowMs = { scope.testScheduler.currentTime },
      )
    fun say(text: String, speaker: Int) {
      scope.backgroundScope.launch { events.emit(SpeechEvent.Final(text, speaker)) }
      scope.testScheduler.runCurrent()
      rule.waitForIdle()
    }
    rule.setContent {
      DevCaptionTheme {
        val captions by session.captions.collectAsState()
        val speakers by dir.speakers.collectAsState()
        LiveScreen(
          LiveUiState(ListenState.Listening, captions = captions, speakers = speakers),
          onStartStop = {},
          onOpenSettings = {},
          onOpenSystemSettings = {},
          onSpeakerEdited = { index, name, me ->
            dir.rename(index, name)
            dir.setMe(index, me)
          },
        )
      }
    }
    say("Hello.", 0)
    say("Hi there.", 1)
    assertEquals(1, count("Hi there."))
    rule.onNodeWithText("Người 2").performClick()
    rule.onNodeWithTag("speaker_me_switch").performClick()
    rule.onNodeWithTag("speaker_save").performClick()
    scope.testScheduler.runCurrent()
    rule.waitForIdle()
    say("Again.", 1)
    assertEquals(1, count("Hello."))
    assertEquals(0, count("Hi there."))
    assertEquals(0, count("Again."))
    assertEquals(
      listOf("Hello.", "Hi there.", "Again."),
      session.allCaptions.value.map { it.english },
    )
    assertEquals(SpeakerInfo(isMe = true), dir.speakers.value[1])
    scope.backgroundScope.cancel()
  }

  @Test fun lightMode_usesTheTokens() = checkColours(dark = false)

  @Test fun darkMode_usesTheTokens() = checkColours(dark = true)

  /** ContrastTest proves that these token pairs reach 4.5:1. */
  private fun checkColours(dark: Boolean) {
    rule.setContent {
      DevCaptionTheme(darkTheme = dark) {
        SpeakerDialogContent("Người 2", "", false, onDismiss = {}, onSave = { _, _ -> })
      }
    }
    val scheme = if (dark) darkDevCaptionScheme() else lightDevCaptionScheme()
    val colors = if (dark) darkDevCaptionColors() else lightDevCaptionColors()
    val expected =
      mapOf(
        "Đổi tên Người 2" to scheme.onSurface,
        "Tên" to scheme.onSurface,
        "Đây là tôi" to scheme.onSurface,
        "Ẩn câu của tôi khỏi phụ đề, vẫn lưu lại" to scheme.onSurfaceVariant,
        "Huỷ" to scheme.onSurface,
        "Lưu" to colors.onGrad,
      )
    val drawn =
      expected.mapValues { (text, _) ->
        val out = mutableListOf<TextLayoutResult>()
        val node = rule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
        out.single().layoutInput.style.color
      }
    assertEquals(expected, drawn)
  }

  @Test
  fun speakerDialogExportsResourceIds() {
    all = listOf(fin(1, 0))
    show()
    rule.onAllNodesWithText("Người 1")[0].performClick()
    for (tag in
      listOf("speaker_name_field", "speaker_me_switch", "speaker_cancel", "speaker_save")) {
      rule
        .onNodeWithTag(tag, useUnmergedTree = true)
        .assert(
          hasAnyAncestor(
            SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
          ) or SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
        )
    }
  }
}
