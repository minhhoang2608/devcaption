package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

/**
 * "Đổi tên Người 2" (mockup LiveSpeakerRename): names a speaker and marks them as the user. An
 * empty name restores "Người N".
 */
@Composable
fun SpeakerDialog(
  currentLabel: String,
  initialName: String,
  initialMe: Boolean,
  onDismiss: () -> Unit,
  onSave: (name: String, isMe: Boolean) -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    SpeakerDialogContent(currentLabel, initialName, initialMe, onDismiss, onSave)
  }
}

@Composable
internal fun SpeakerDialogContent(
  currentLabel: String,
  initialName: String,
  initialMe: Boolean,
  onDismiss: () -> Unit,
  onSave: (name: String, isMe: Boolean) -> Unit,
) {
  var name by rememberSaveable { mutableStateOf(initialName) }
  var me by rememberSaveable { mutableStateOf(initialMe) }
  val scheme = MaterialTheme.colorScheme
  val title = stringResource(R.string.live_speaker_rename_title, currentLabel)
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        // The dialog is its own window: the shell's resource-id export does not reach it.
        .semantics {
          testTagsAsResourceId = true
          paneTitle = title
        }
        .testTag("speaker_dialog"),
    shape = MaterialTheme.shapes.large,
    color = scheme.surface,
    contentColor = scheme.onSurface,
  ) {
    // Scrolls, so the buttons stay reachable with a large font above the keyboard.
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
      )
      NameField(name) { name = it }
      MeSwitch(me) { me = it }
      Buttons(onCancel = onDismiss, onSave = { onSave(name.trim(), me) })
    }
  }
}

@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit) {
  val label = stringResource(R.string.live_speaker_name)
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      placeholder = { Text(stringResource(R.string.live_speaker_name_hint)) },
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      shape = MaterialTheme.shapes.small,
      modifier =
        Modifier.fillMaxWidth()
          .semantics { contentDescription = label }
          .testTag("speaker_name_field"),
    )
  }
}

/** The whole row is the switch, so TalkBack reads the text with it. */
@Composable
private fun MeSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .heightIn(min = 48.dp)
      .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
      .testTag("speaker_me_switch"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(Modifier.weight(1f)) {
      Text(stringResource(R.string.live_speaker_is_me), style = MaterialTheme.typography.bodyLarge)
      Text(
        stringResource(R.string.live_speaker_is_me_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(checked = checked, onCheckedChange = null)
  }
}

@Composable
private fun Buttons(onCancel: () -> Unit, onSave: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Button(
      onClick = onCancel,
      modifier =
        Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).testTag("speaker_cancel"),
      shape = PillShape,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = LocalDevCaptionColors.current.codeBg,
          contentColor = MaterialTheme.colorScheme.onSurface,
        ),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Text(stringResource(R.string.session_cancel), textAlign = TextAlign.Center)
    }
    GradientPillButton(
      stringResource(R.string.live_speaker_save),
      onClick = onSave,
      modifier = Modifier.weight(1f).fillMaxHeight().testTag("speaker_save"),
    )
  }
}
