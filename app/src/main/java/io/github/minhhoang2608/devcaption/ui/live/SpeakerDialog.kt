package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R

/** Rename a speaker and mark them as "Tôi". An empty name restores "Người N". */
@Composable
fun SpeakerDialog(
  title: String,
  initialName: String,
  initialMe: Boolean,
  onDismiss: () -> Unit,
  onSave: (name: String, isMe: Boolean) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var me by remember { mutableStateOf(initialMe) }
  AlertDialog(
    // The dialog is its own window: the shell's resource-id export does not reach it.
    modifier = Modifier.semantics { testTagsAsResourceId = true },
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("speaker_name_field"),
        )
        Row(
          Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(R.string.live_speaker_me))
          Switch(
            checked = me,
            onCheckedChange = { me = it },
            modifier = Modifier.testTag("speaker_me_switch"),
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(name.trim(), me) },
        modifier = Modifier.testTag("speaker_save"),
      ) {
        Text(stringResource(R.string.live_speaker_save))
      }
    },
  )
}
