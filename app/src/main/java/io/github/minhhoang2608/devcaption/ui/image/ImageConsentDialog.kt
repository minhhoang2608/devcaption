package io.github.minhhoang2608.devcaption.ui.image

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

/** Asks once whether images may be sent to an AI model. The two answers have the same size. */
@Composable
fun ImageConsentDialog(onConsent: (Boolean) -> Unit, onCancel: () -> Unit) {
  Dialog(
    onDismissRequest = onCancel,
    properties = DialogProperties(dismissOnClickOutside = false),
  ) {
    ImageConsentContent(onConsent)
  }
}

@Composable
internal fun ImageConsentContent(onConsent: (Boolean) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val title = stringResource(R.string.image_consent_title)
  Surface(
    // The dialog is its own window: the shell's testTagsAsResourceId does not reach it.
    modifier =
      Modifier.fillMaxWidth()
        .semantics {
          testTagsAsResourceId = true
          paneTitle = title
        }
        .testTag("image_consent_dialog"),
    shape = MaterialTheme.shapes.large,
    color = scheme.surface,
    contentColor = scheme.onSurface,
  ) {
    // Scrolls, so the answers stay reachable with a large font on a small screen.
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleLarge)
      Text(
        stringResource(R.string.image_consent_text),
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
      )
      Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = { onConsent(false) },
          modifier =
            Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).testTag("image_consent_deny"),
          shape = PillShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = LocalDevCaptionColors.current.codeBg,
              contentColor = scheme.onSurface,
            ),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
          Text(stringResource(R.string.image_consent_deny), textAlign = TextAlign.Center)
        }
        GradientPillButton(
          stringResource(R.string.image_consent_allow),
          { onConsent(true) },
          Modifier.weight(1f).fillMaxHeight().testTag("image_consent_allow"),
        )
      }
    }
  }
}
