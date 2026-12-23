package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R

/**
 * "Câu của tôi đã ẩn": the place of the captions a "Đây là tôi" mark hides. It lines up with the
 * caption text column and opens the speaker dialog when tapped.
 */
@Composable
internal fun HiddenOwnRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
  val a11y = stringResource(R.string.live_hidden_own_a11y)
  Box(
    modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(role = Role.Button, onClick = onClick)
      .semantics(mergeDescendants = true) { contentDescription = a11y }
      .padding(start = AvatarStart + AvatarSize + AvatarGap, end = 16.dp)
      .testTag("caption_hidden_own"),
    contentAlignment = Alignment.CenterStart,
  ) {
    Text(
      stringResource(R.string.live_hidden_own),
      fontSize = 13.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
