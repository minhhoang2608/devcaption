package io.github.minhhoang2608.devcaption.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

/** The "deleted, undo?" message of the design. TalkBack reads [message] when it appears. */
@Composable
fun UndoBar(
  message: String,
  actionLabel: String,
  onUndo: () -> Unit,
  actionTestTag: String,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val style = MaterialTheme.typography.labelLarge
  Row(
    modifier
      .fillMaxWidth()
      .background(scheme.inverseSurface, RoundedCornerShape(20.dp))
      .padding(start = 18.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      message,
      style = style,
      fontWeight = FontWeight.Normal,
      color = scheme.inverseOnSurface,
      modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
    )
    Box(
      Modifier.clip(PillShape)
        .clickable(role = Role.Button, onClick = onUndo)
        .testTag(actionTestTag)
        .heightIn(min = 48.dp)
        .padding(horizontal = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        actionLabel,
        style = style,
        fontWeight = FontWeight.Bold,
        textDecoration = TextDecoration.Underline,
        color = scheme.inverseOnSurface,
      )
    }
  }
}
