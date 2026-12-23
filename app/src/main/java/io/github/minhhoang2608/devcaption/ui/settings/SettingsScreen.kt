package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.nav.SettingsSubScreen
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SettingsRoute(onOpen: (SettingsSubScreen) -> Unit = {}, modifier: Modifier = Modifier) {
  val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
  val state by vm.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val copied = stringResource(R.string.translate_copied)
  // Also after coming back from a sub-screen.
  LaunchedEffect(vm) { vm.refreshCallsToday() }
  LaunchedEffect(vm) {
    // The latest event replaces the snackbar, so repeated taps don't queue them.
    vm.events.collectLatest { event ->
      when (event) {
        SettingsEvent.VersionCopied -> snackbar.showSnackbar(copied)
      }
    }
  }
  SettingsScreen(
    state,
    vm::onInputChange,
    vm::onSave,
    vm::onCheck,
    modifier,
    vm.prefsActions(),
    onOpen,
    vm::onCopyVersion,
    snackbar,
    vm::onKeySheetClosed,
  )
}

/** The callbacks of the preferences, shared by Cài đặt and its sub-screens. */
fun SettingsViewModel.prefsActions() =
  PrefsActions(
    onThemeMode = this::onThemeMode,
    onModelIdInput = this::onModelIdInput,
    onAddTypedModel = this::onAddTypedModel,
    onAddCatalogModel = this::onAddCatalogModel,
    onMoveModel = this::onMoveModel,
    onRemoveModel = this::onRemoveModel,
    onCaptionSize = this::onCaptionSize,
    onDailyCapInput = this::onDailyCapInput,
    onOfflineOnly = this::onOfflineOnly,
    onShowLatency = this::onShowLatency,
    onCopyLatencyLog = this::onCopyLatencyLog,
    onSpeechSource = this::onSpeechSource,
    onDownloadPack = this::onDownloadPack,
    onDeletePack = this::onDeletePack,
    onVisionAi = this::onVisionAi,
    onVisionMoveUp = this::onVisionMoveUp,
    onVisionRemoveBackup = this::onVisionRemoveBackup,
    onVisionAddCatalog = this::onVisionAddCatalog,
  )

@Composable
fun SettingsScreen(
  state: SettingsUiState,
  onInputChange: (KeyService, String) -> Unit,
  onSave: (KeyService) -> Unit,
  onCheck: (KeyService) -> Unit,
  modifier: Modifier = Modifier,
  prefsActions: PrefsActions = PrefsActions(),
  onOpen: (SettingsSubScreen) -> Unit = {},
  onCopyVersion: () -> Unit = {},
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  onKeySheetClosed: (KeyService) -> Unit = {},
) {
  Box(modifier.fillMaxSize().testTag("screen_settings").imePadding()) {
    Column(
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AppearanceSection(state.prefs.themeMode, prefsActions.onThemeMode)
      KeySettingsGroup(state.keys, onInputChange, onSave, onCheck, onKeySheetClosed)
      TranslateSettingsGroup(state.prefs, prefsActions, onOpen)
      LiveSettingsGroup(state.prefs, prefsActions)
      // The mockup gives this group no heading: its only row has the same name.
      SettingsCard {
        SettingsLinkRow(
          stringResource(R.string.stats_title),
          state.callsToday?.let { stringResource(R.string.settings_calls_today, it) },
          { onOpen(SettingsSubScreen.Stats) },
          Modifier.testTag("settings_stats"),
        )
      }
      VersionLine(state.versionLine, onCopyVersion)
    }
    SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
  }
}

@Composable
private fun VersionLine(line: String, onCopy: () -> Unit) {
  Text(
    line,
    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.small)
        .clickable(
          role = Role.Button,
          onClickLabel = stringResource(R.string.translate_copy),
          onClick = onCopy,
        )
        .heightIn(min = 48.dp)
        .wrapContentHeight(Alignment.CenterVertically)
        .testTag("settings_version"),
  )
}
