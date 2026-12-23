package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.PackState

/** "Gói dịch offline". Shares the view model of Cài đặt, so a download goes on after Back. */
@Composable
fun OfflinePackRoute(vm: SettingsViewModel, modifier: Modifier = Modifier) {
  val state by vm.state.collectAsStateWithLifecycle()
  OfflinePackScreen(state.prefs.pack, vm.prefsActions(), modifier)
}

@Composable
fun PackState.text(): String =
  when (this) {
    PackState.NotDownloaded -> stringResource(R.string.pack_not_downloaded)
    is PackState.Downloading -> stringResource(R.string.pack_downloading, percent)
    PackState.Downloaded -> stringResource(R.string.pack_downloaded)
    PackState.WifiRequired -> stringResource(R.string.pack_wifi_required)
    PackState.Failed -> stringResource(R.string.pack_failed)
  }

@Composable
fun OfflinePackScreen(pack: PackState, actions: PrefsActions, modifier: Modifier = Modifier) {
  SettingsSubScreenColumn(modifier.testTag("screen_settings_pack")) {
    Text(stringResource(R.string.pack_title), style = MaterialTheme.typography.bodyLarge)
    Text(
      pack.text(),
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.testTag("pack_state"),
    )
    when (pack) {
      is PackState.Downloading ->
        LinearProgressIndicator(
          progress = { pack.percent / 100f },
          modifier = Modifier.fillMaxWidth().testTag("pack_progress"),
        )
      PackState.Downloaded ->
        OutlinedButton(
          onClick = actions.onDeletePack,
          shape = CircleShape,
          modifier = Modifier.testTag("pack_delete"),
        ) {
          Text(stringResource(R.string.pack_delete))
        }
      else ->
        Button(
          onClick = actions.onDownloadPack,
          shape = CircleShape,
          modifier = Modifier.testTag("pack_download"),
        ) {
          Text(stringResource(R.string.pack_download))
        }
    }
  }
}
