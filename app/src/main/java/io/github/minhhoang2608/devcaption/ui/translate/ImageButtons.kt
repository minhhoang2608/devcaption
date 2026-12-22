package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R

/** "Chụp ảnh" and "Chọn ảnh" under the input box. */
@Composable
internal fun ImageButtons(onTakePhoto: () -> Unit, onPickImage: () -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    OutlinedButton(
      onClick = onTakePhoto,
      modifier = Modifier.heightIn(min = 48.dp).testTag("translate_take_photo"),
    ) {
      Text(stringResource(R.string.translate_take_photo))
    }
    OutlinedButton(
      onClick = onPickImage,
      modifier = Modifier.heightIn(min = 48.dp).testTag("translate_pick_image"),
    ) {
      Text(stringResource(R.string.translate_pick_image))
    }
  }
}
