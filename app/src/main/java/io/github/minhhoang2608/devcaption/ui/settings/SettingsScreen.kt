package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
) {
  Box(modifier.fillMaxSize().testTag("screen_settings").imePadding()) {
    Column(
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AppearanceSection(state.prefs.themeMode, prefsActions.onThemeMode)
      SettingsGroup(stringResource(R.string.settings_group_keys)) {
        state.keys.entries.forEachIndexed { i, (service, section) ->
          if (i > 0) SettingsDivider()
          KeySection(service, section, onInputChange, onSave, onCheck)
        }
      }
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

private fun KeyService.tag() = name.lowercase()

@Composable
private fun KeySection(
  service: KeyService,
  section: KeySectionState,
  onInputChange: (KeyService, String) -> Unit,
  onSave: (KeyService) -> Unit,
  onCheck: (KeyService) -> Unit,
) {
  val tag = service.tag()
  val focusManager = LocalFocusManager.current
  val keyboard = LocalSoftwareKeyboardController.current
  val maskedBringIntoView = remember { BringIntoViewRequester() }
  var seenMasked by remember { mutableStateOf(section.masked) }
  LaunchedEffect(section.masked) {
    if (section.masked != seenMasked) {
      seenMasked = section.masked
      if (section.masked != null) maskedBringIntoView.bringIntoView()
    }
  }
  val title =
    when (service) {
      KeyService.OPENROUTER -> R.string.settings_openrouter
      KeyService.DEEPGRAM -> R.string.settings_deepgram
      KeyService.SONIOX -> R.string.settings_soniox
    }
  Column(
    Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
    if (service == KeyService.SONIOX) {
      Text(
        stringResource(R.string.settings_soniox_optional),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("key_optional_soniox"),
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
      OutlinedTextField(
        value = section.input,
        onValueChange = { onInputChange(service, it) },
        label = { Text(stringResource(R.string.settings_key_hint)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.weight(1f).testTag("key_input_$tag"),
      )
      Button(
        onClick = {
          focusManager.clearFocus()
          keyboard?.hide()
          onSave(service)
        },
        enabled = section.input.isNotBlank(),
        shape = CircleShape,
        modifier = Modifier.padding(top = 8.dp).testTag("key_save_$tag"),
      ) {
        Text(stringResource(R.string.settings_save))
      }
    }
    Text(
      text =
        section.masked?.let { stringResource(R.string.settings_key_saved, it) }
          ?: stringResource(R.string.settings_no_key),
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.bringIntoViewRequester(maskedBringIntoView).testTag("key_masked_$tag"),
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedButton(
        onClick = { onCheck(service) },
        enabled = section.masked != null && !section.checking,
        shape = CircleShape,
        modifier = Modifier.testTag("key_check_$tag"),
      ) {
        Text(stringResource(R.string.settings_check))
      }
      if (section.checking) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp).testTag("key_check_progress_$tag"),
          strokeWidth = 2.dp,
        )
      }
    }
    section.result?.let { result ->
      val isOk = result is CheckUi.Valid
      Text(
        text = result.text(),
        color = if (isOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().testTag("key_result_$tag"),
      )
    }
  }
}

@Composable
private fun CheckUi.text(): String =
  when (this) {
    CheckUi.Valid -> stringResource(R.string.key_valid)
    CheckUi.Invalid -> stringResource(R.string.key_invalid)
    CheckUi.NoNetwork -> stringResource(R.string.key_no_network)
    is CheckUi.Other ->
      if (code != null) stringResource(R.string.key_other_error, code, message)
      else stringResource(R.string.key_other_error_no_code, message)
  }
