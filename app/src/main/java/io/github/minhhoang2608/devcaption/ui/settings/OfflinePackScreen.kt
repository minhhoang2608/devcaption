package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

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
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  SettingsSubScreenColumn(modifier.testTag("screen_settings_pack")) {
    SettingsCard {
      Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          stringResource(R.string.pack_title),
          style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
          pack.text(),
          style = MaterialTheme.typography.bodyMedium,
          color = muted,
          modifier =
            Modifier.semantics {
                // The percent is on the bar; announcing each step would never stop talking.
                if (pack !is PackState.Downloading) liveRegion = LiveRegionMode.Polite
              }
              .testTag("pack_state"),
        )
        when (pack) {
          is PackState.Downloading -> {
            PackProgressBar(pack.percent, Modifier.testTag("pack_progress"))
            Text(
              stringResource(R.string.pack_note),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal),
              color = muted,
            )
          }
          PackState.Downloaded ->
            FilledTonalButton(
              onClick = actions.onDeletePack,
              shape = PillShape,
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pack_delete"),
            ) {
              Text(stringResource(R.string.pack_delete))
            }
          PackState.NotDownloaded,
          PackState.WifiRequired,
          PackState.Failed ->
            GradientPillButton(
              stringResource(R.string.pack_download),
              onClick = actions.onDownloadPack,
              modifier = Modifier.fillMaxWidth().testTag("pack_download"),
            )
        }
      }
    }
  }
}

@Composable
private fun PackProgressBar(percent: Int, modifier: Modifier = Modifier) {
  val colors = LocalDevCaptionColors.current
  val progress = percent.coerceIn(0, 100) / 100f
  Spacer(
    modifier
      .semantics(mergeDescendants = true) {
        progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
      }
      .fillMaxWidth()
      .height(10.dp)
      .clip(PillShape)
      .background(colors.divider)
      .drawBehind {
        val filled = Size(size.width * progress, size.height)
        val (start, end) = cssGradientLine(100f, filled)
        drawRoundRect(
          Brush.linearGradient(listOf(colors.gradStart, colors.gradEnd), start, end),
          size = filled,
          cornerRadius = CornerRadius(size.height / 2),
        )
      }
  )
}
