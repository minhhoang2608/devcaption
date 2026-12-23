package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** An action on an [ErrorBanner], drawn as a filled pill button. */
internal data class BannerAction(val label: String, val tag: String, val onClick: () -> Unit)

/**
 * Full-width error banner at the top of a screen. `docs/design/` has no banner, so it uses the
 * shared tokens: `errorContainer` (alert) background with `onErrorContainer` (on-alert) text, 14sp
 * label text, the 14dp screen inset (`.scr`) with 6dp top and bottom, and an optional filled pill
 * action.
 */
@Composable
internal fun ErrorBanner(
  text: String,
  modifier: Modifier = Modifier,
  textModifier: Modifier = Modifier,
  action: BannerAction? = null,
) {
  Row(
    modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.errorContainer)
      .padding(horizontal = 14.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onErrorContainer,
      modifier = Modifier.weight(1f).then(textModifier),
    )
    if (action != null) {
      Button(
        onClick = action.onClick,
        shape = RoundedCornerShape(99.dp),
        modifier = Modifier.testTag(action.tag),
      ) {
        Text(action.label, fontWeight = FontWeight.Bold)
      }
    }
  }
}
