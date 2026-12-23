package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** "Model xem ảnh". Shares the view model of Cài đặt; the free list loads when it opens. */
@Composable
fun VisionModelListRoute(vm: SettingsViewModel, modifier: Modifier = Modifier) {
  val state by vm.state.collectAsStateWithLifecycle()
  LaunchedEffect(vm) { vm.loadCatalog() }
  VisionModelListScreen(state.prefs, vm.prefsActions(), modifier)
}

/** The vision models: main, backup and the free catalog. */
@Composable
fun VisionModelListScreen(prefs: PrefsState, actions: PrefsActions, modifier: Modifier = Modifier) {
  val models = listOfNotNull(prefs.visionModel, prefs.visionBackupModel)
  SettingsSubScreenColumn(modifier.testTag("screen_settings_vision_models")) {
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
      HorizontalDivider(thickness = 1.dp, color = LocalDevCaptionColors.current.divider)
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
        HorizontalDivider(thickness = 1.dp, color = LocalDevCaptionColors.current.divider)
      }
    }
  }
}
