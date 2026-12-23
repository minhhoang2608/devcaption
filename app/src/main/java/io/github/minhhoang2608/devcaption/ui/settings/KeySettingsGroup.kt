package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.KeyStatus
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

internal fun KeyService.tag() = name.lowercase()

internal val KeyService.titleRes: Int
  get() =
    when (this) {
      KeyService.OPENROUTER -> R.string.settings_openrouter
      KeyService.DEEPGRAM -> R.string.settings_deepgram
      KeyService.SONIOX -> R.string.settings_soniox
    }

/** One row per API key; a tap opens the sheet to change or check that key. */
@Composable
fun KeySettingsGroup(
  keys: Map<KeyService, KeySectionState>,
  onInputChange: (KeyService, String) -> Unit,
  onSave: (KeyService) -> Unit,
  onCheck: (KeyService) -> Unit,
  onSheetClosed: (KeyService) -> Unit,
) {
  var opened by rememberSaveable { mutableStateOf<KeyService?>(null) }
  SettingsGroup(stringResource(R.string.settings_group_keys)) {
    keys.entries.forEachIndexed { i, (service, section) ->
      if (i > 0) SettingsDivider()
      KeyRow(service, section, onClick = { opened = service })
    }
  }
  opened?.let { service ->
    KeySheet(
      service,
      keys.getValue(service),
      onInputChange = { onInputChange(service, it) },
      onSave = { onSave(service) },
      onCheck = { onCheck(service) },
      onClosed = {
        opened = null
        onSheetClosed(service)
      },
    )
  }
}

/** The shortened key and the stored status. The status moves below the name when both don't fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyRow(service: KeyService, section: KeySectionState, onClick: () -> Unit) {
  val tag = service.tag()
  Box(
    Modifier.fillMaxWidth()
      .clickable(role = Role.Button, onClick = onClick)
      .heightIn(min = 60.dp)
      .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
      .testTag("key_row_$tag"),
    contentAlignment = Alignment.CenterStart,
  ) {
    FlowRow(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Column(Modifier.align(Alignment.CenterVertically).padding(end = 10.dp)) {
        Text(stringResource(service.titleRes), style = MaterialTheme.typography.bodyLarge)
        if (section.masked != null) KeyRowSubtitle(section.masked, "key_masked_$tag")
        else if (service == KeyService.SONIOX)
          KeyRowSubtitle(stringResource(R.string.settings_soniox_optional), "key_optional_$tag")
      }
      section.status?.let {
        KeyStatusChip(
          it,
          Modifier.align(Alignment.CenterVertically),
          // On the text, so a flow can match the id and the label.
          textModifier = Modifier.testTag("key_status_$tag"),
        )
      }
    }
  }
}

@Composable
private fun KeyRowSubtitle(text: String, tag: String) {
  Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.testTag(tag),
  )
}

/** The label of the last check in the colours of its answer. */
@Composable
internal fun KeyStatusChip(
  status: KeyStatus,
  modifier: Modifier = Modifier,
  textModifier: Modifier = Modifier,
  withIcon: Boolean = false,
) {
  val colors = LocalDevCaptionColors.current
  val (background, content) =
    when (status) {
      KeyStatus.VALID -> colors.success to colors.onSuccess
      KeyStatus.MISSING -> colors.warning to colors.onWarning
      KeyStatus.INVALID -> colors.alert to colors.onAlert
      KeyStatus.UNCHECKED -> colors.codeBg to MaterialTheme.colorScheme.onSurfaceVariant
    }
  Row(
    modifier.clip(PillShape).background(background).padding(horizontal = 11.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (withIcon && status == KeyStatus.VALID)
      Icon(
        painterResource(R.drawable.ic_check),
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = content,
      )
    Text(
      stringResource(status.labelRes),
      style = MaterialTheme.typography.labelMedium,
      color = content,
      modifier = textModifier,
    )
  }
}
