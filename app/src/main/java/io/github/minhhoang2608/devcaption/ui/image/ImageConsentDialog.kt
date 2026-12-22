package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.minhhoang2608.devcaption.R

/** Asks once whether images may be sent to an AI model. Both answers have equal visual weight. */
@Composable
fun ImageConsentDialog(onConsent: (Boolean) -> Unit, onCancel: () -> Unit) {
  AlertDialog(
    onDismissRequest = onCancel,
    properties = DialogProperties(dismissOnClickOutside = false),
    // The dialog is its own window: the shell's testTagsAsResourceId does not reach it.
    modifier = Modifier.semantics { testTagsAsResourceId = true }.testTag("image_consent_dialog"),
    text = { Text(stringResource(R.string.image_consent_text)) },
    confirmButton = {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { onConsent(true) },
          modifier = Modifier.weight(1f).testTag("image_consent_allow"),
        ) {
          Text(stringResource(R.string.image_consent_allow))
        }
        OutlinedButton(
          onClick = { onConsent(false) },
          modifier = Modifier.weight(1f).testTag("image_consent_deny"),
        ) {
          Text(stringResource(R.string.image_consent_deny))
        }
      }
    },
  )
}
