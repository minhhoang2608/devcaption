package io.github.minhhoang2608.devcaption.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

/** A secondary action of the design: a flat pill with an icon and a label that may wrap. */
@Composable
internal fun IconPillButton(
  text: String,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  container: Color = MaterialTheme.colorScheme.primaryContainer,
  content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
  iconScale: () -> Float = { 1f },
) {
  Row(
    modifier
      .heightIn(min = 48.dp)
      .clip(PillShape)
      .background(container)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
  ) {
    Icon(
      painterResource(icon),
      contentDescription = null,
      modifier =
        Modifier.size(20.dp).graphicsLayer {
          scaleX = iconScale()
          scaleY = iconScale()
        },
      tint = content,
    )
    Text(
      text,
      Modifier.weight(1f, fill = false),
      style = MaterialTheme.typography.labelLarge,
      color = content,
      textAlign = TextAlign.Center,
    )
  }
}
