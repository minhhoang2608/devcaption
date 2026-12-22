package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** The "Dùng AI xem ảnh" switch and the vision model list (main, backup, free catalog). */
@Composable
fun VisionSettingsSection(prefs: PrefsState, actions: PrefsActions) {
  val models = listOfNotNull(prefs.visionModel, prefs.visionBackupModel)
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .toggleable(
            value = prefs.visionAi,
            role = Role.Switch,
            onValueChange = actions.onVisionAi,
          )
          .testTag("pref_vision_ai"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        stringResource(R.string.pref_vision_ai),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.weight(1f),
      )
      Switch(checked = prefs.visionAi, onCheckedChange = null)
    }
    Text(
      stringResource(R.string.pref_vision_models_title),
      style = MaterialTheme.typography.titleMedium,
    )
    models.forEachIndexed { i, id ->
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          id,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f).testTag("pref_vision_model_$i"),
        )
        if (i == 1) {
          IconButton(
            onClick = actions.onVisionMoveUp,
            modifier = Modifier.testTag("pref_vision_up_1"),
          ) {
            Icon(painterResource(R.drawable.ic_arrow_up), stringResource(R.string.pref_move_up))
          }
          IconButton(
            onClick = actions.onVisionRemoveBackup,
            modifier = Modifier.testTag("pref_vision_remove_1"),
          ) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.pref_model_remove))
          }
        }
      }
      HorizontalDivider(thickness = 1.dp, color = LocalDevCaptionColors.current.rowDivider)
    }
    if (prefs.visionCatalog.isNotEmpty()) {
      Text(
        stringResource(R.string.pref_model_catalog_title),
        style = MaterialTheme.typography.labelLarge,
      )
      prefs.visionCatalog.forEachIndexed { i, id ->
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text(id, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
          IconButton(
            onClick = { actions.onVisionAddCatalog(id) },
            modifier = Modifier.testTag("pref_vision_catalog_add_$i"),
          ) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.pref_model_add))
          }
        }
        HorizontalDivider(thickness = 1.dp, color = LocalDevCaptionColors.current.rowDivider)
      }
    }
  }
}
