package io.github.minhhoang2608.devcaption.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** Floating rounded bottom bar with the four top-level tabs (design README § Thành phần chung). */
@Composable
fun FloatingTabBar(
  selected: TopLevelTab,
  onSelect: (TopLevelTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extra = LocalDevCaptionColors.current
  Row(
    modifier
      .navigationBarsPadding()
      .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
      .fillMaxWidth()
      .background(extra.surface, RoundedCornerShape(28.dp))
      .padding(6.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TopLevelTab.entries.forEach { tab ->
      val isSelected = tab == selected
      val shape = RoundedCornerShape(22.dp)
      val pill =
        if (isSelected)
          Modifier.background(
            Brush.linearGradient(
              listOf(MaterialTheme.colorScheme.primaryContainer, extra.containerAlt)
            ),
            shape,
          )
        else Modifier
      Box(
        Modifier.weight(1f)
          .heightIn(min = 56.dp)
          .clip(shape)
          .then(pill)
          .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })
          .testTag(tab.testTag),
        contentAlignment = Alignment.Center,
      ) {
        val color =
          if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(painterResource(tab.icon), contentDescription = null, Modifier.size(24.dp), color)
          Text(
            stringResource(tab.label),
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}
