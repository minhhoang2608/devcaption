package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import kotlin.math.roundToInt

/** Group "Phụ đề trực tiếp": caption size, speech source and the translation time. */
@Composable
fun LiveSettingsGroup(prefs: PrefsState, actions: PrefsActions) {
  SettingsGroup(stringResource(R.string.settings_group_live)) {
    CaptionSize(prefs, actions.onCaptionSize)
    SettingsDivider()
    SpeechSourceRow(prefs.speechSource, actions.onSpeechSource)
    SettingsDivider()
    SettingsSwitchRow(
      stringResource(R.string.pref_show_latency),
      stringResource(R.string.pref_show_latency_subtitle),
      prefs.showLatency,
      actions.onShowLatency,
      Modifier.testTag("pref_show_latency"),
    )
    if (prefs.showLatency) {
      SettingsDivider()
      SettingsActionRow(
        stringResource(R.string.pref_copy_latency),
        actions.onCopyLatencyLog,
        Modifier.testTag("pref_copy_latency"),
      )
      prefs.latencyCopiedLines?.let { count ->
        Text(
          if (count == 0) stringResource(R.string.pref_copy_latency_empty)
          else stringResource(R.string.pref_copy_latency_done, count),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier =
            Modifier.padding(start = 18.dp, end = 18.dp, bottom = 12.dp)
              .testTag("pref_copy_latency_result"),
        )
      }
    }
  }
}

/** The sample sentence in the chosen size, and the slider below it. */
@Composable
private fun CaptionSize(prefs: PrefsState, onCaptionSize: (Int) -> Unit) {
  val range = AppSettings.CAPTION_SIZE_RANGE
  val title = stringResource(R.string.pref_caption_title)
  val value = stringResource(R.string.pref_caption_value, prefs.captionViSp, prefs.captionEnSp)
  Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp)) {
    Text(
      stringResource(R.string.pref_caption_preview_vi),
      fontSize = prefs.captionViSp.sp,
      fontWeight = FontWeight.Medium,
      lineHeight = 1.35.em,
    )
    Text(
      stringResource(R.string.pref_caption_preview_en),
      fontSize = prefs.captionEnSp.sp,
      fontWeight = FontWeight.Normal,
      lineHeight = 1.45.em,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
      Modifier.fillMaxWidth().padding(top = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val mark = stringResource(R.string.pref_caption_mark)
      Text(mark, Modifier.clearAndSetSemantics {}, fontSize = 14.sp)
      Slider(
        value = prefs.captionViSp.toFloat(),
        onValueChange = { onCaptionSize(it.roundToInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = range.last - range.first - 1,
        modifier =
          Modifier.weight(1f)
            .semantics {
              contentDescription = title
              stateDescription = value
            }
            .testTag("pref_caption_slider"),
      )
      Text(mark, Modifier.clearAndSetSemantics {}, fontSize = 22.sp, lineHeight = 1.35.em)
    }
  }
}

@Composable
private fun SpeechSourceRow(selected: SpeechSource, onSelect: (SpeechSource) -> Unit) {
  val options =
    listOf(
      SpeechSource.AUTO to R.string.pref_speech_source_auto,
      SpeechSource.DEEPGRAM to R.string.pref_speech_source_deepgram,
      SpeechSource.SONIOX to R.string.pref_speech_source_soniox,
    )
  val value =
    when (selected) {
      SpeechSource.AUTO -> R.string.pref_speech_source_auto_detail
      SpeechSource.DEEPGRAM -> R.string.pref_speech_source_deepgram
      SpeechSource.SONIOX -> R.string.pref_speech_source_soniox
    }
  SettingsExpandableRow(
    stringResource(R.string.pref_speech_source_title),
    stringResource(value),
    Modifier.testTag("settings_speech_source"),
  ) {
    Column(Modifier.selectableGroup()) {
      options.forEach { (source, label) ->
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .selectable(
                selected = source == selected,
                role = Role.RadioButton,
                onClick = { onSelect(source) },
              )
              .testTag("pref_speech_source_${source.name.lowercase()}"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(selected = source == selected, onClick = null)
          Text(
            stringResource(label),
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
          )
        }
      }
    }
  }
}
