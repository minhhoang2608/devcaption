package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import io.github.minhhoang2608.devcaption.data.fake.FakeSpeakerDirectory
import io.github.minhhoang2608.devcaption.domain.Caption
import io.github.minhhoang2608.devcaption.domain.CaptionSource
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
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
            title = dir.displayName(i),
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
  fun speakerDialogExportsResourceIds() {
    all = listOf(fin(1, 0))
    show()
    rule.onAllNodesWithText("Người 1")[0].performClick()
    for (tag in listOf("speaker_name_field", "speaker_me_switch", "speaker_save")) {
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
