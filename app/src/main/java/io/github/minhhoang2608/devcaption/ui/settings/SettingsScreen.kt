package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.AppSettings
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(onOpenStats: () -> Unit = {}, modifier: Modifier = Modifier) {
  val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
  val state by vm.state.collectAsStateWithLifecycle()
  // The free lists are still part of this screen, so they load with it (#473 moves them out).
  LaunchedEffect(vm) { vm.loadCatalog() }
  val actions =
    PrefsActions(
      onThemeMode = vm::onThemeMode,
      onModelIdInput = vm::onModelIdInput,
      onAddTypedModel = vm::onAddTypedModel,
      onAddCatalogModel = vm::onAddCatalogModel,
      onMoveModel = vm::onMoveModel,
      onRemoveModel = vm::onRemoveModel,
      onCaptionSize = vm::onCaptionSize,
      onDailyCapInput = vm::onDailyCapInput,
      onOfflineOnly = vm::onOfflineOnly,
      onShowLatency = vm::onShowLatency,
      onCopyLatencyLog = vm::onCopyLatencyLog,
      onSpeechSource = vm::onSpeechSource,
      onDownloadPack = vm::onDownloadPack,
      onDeletePack = vm::onDeletePack,
      onVisionAi = vm::onVisionAi,
      onVisionMoveUp = vm::onVisionMoveUp,
      onVisionRemoveBackup = vm::onVisionRemoveBackup,
      onVisionAddCatalog = vm::onVisionAddCatalog,
    )
  SettingsScreen(state, vm::onInputChange, vm::onSave, vm::onCheck, modifier, actions, onOpenStats)
}

/** Text field corner radius from the design tokens (`.ta{border-radius:10px}`). */
private val InputShape = RoundedCornerShape(10.dp)

@Composable
fun SettingsScreen(
  state: SettingsUiState,
  onInputChange: (KeyService, String) -> Unit,
  onSave: (KeyService) -> Unit,
  onCheck: (KeyService) -> Unit,
  modifier: Modifier = Modifier,
  prefsActions: PrefsActions = PrefsActions(),
  onOpenStats: () -> Unit = {},
) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("screen_settings")
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    AppearanceSection(state.prefs.themeMode, prefsActions.onThemeMode)
    state.keys.forEach { (service, section) ->
      KeySection(service, section, onInputChange, onSave, onCheck)
    }
    ModelsSection(state.prefs, prefsActions)
    VisionSettingsSection(state.prefs, prefsActions)
    CaptionSizeSection(state.prefs, prefsActions)
    LimitsSection(state.prefs, prefsActions)
    SpeechSourceSection(state.prefs, prefsActions)
    PackSection(state.prefs.pack, prefsActions)
    Text(
      stringResource(R.string.stats_title),
      style = MaterialTheme.typography.titleMedium,
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 48.dp)
          .clickable(role = Role.Button, onClick = onOpenStats)
          .wrapContentHeight(Alignment.CenterVertically)
          .testTag("settings_stats"),
    )
  }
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
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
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
        shape = InputShape,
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

@Composable
private fun ModelsSection(prefs: PrefsState, actions: PrefsActions) {
  val models = prefs.selectedModels
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.pref_models_title), style = MaterialTheme.typography.titleMedium)
    models.forEachIndexed { i, id ->
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).testTag("pref_model_$i")) {
          Text(id, style = MaterialTheme.typography.bodyMedium)
          if (id in prefs.unavailable) {
            Text(
              stringResource(R.string.pref_model_unavailable),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.testTag("pref_model_unavailable_$i"),
            )
          }
        }
        IconButton(
          onClick = { actions.onMoveModel(id, true) },
          enabled = i > 0,
          modifier = Modifier.testTag("pref_model_up_$i"),
        ) {
          Icon(painterResource(R.drawable.ic_arrow_up), stringResource(R.string.pref_move_up))
        }
        IconButton(
          onClick = { actions.onMoveModel(id, false) },
          enabled = i < models.lastIndex,
          modifier = Modifier.testTag("pref_model_down_$i"),
        ) {
          Icon(painterResource(R.drawable.ic_arrow_down), stringResource(R.string.pref_move_down))
        }
        IconButton(
          onClick = { actions.onRemoveModel(id) },
          enabled = models.size > 1,
          modifier = Modifier.testTag("pref_model_remove_$i"),
        ) {
          Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.pref_model_remove))
        }
      }
      HorizontalDivider(
        Modifier.testTag("pref_model_divider_$i"),
        thickness = 1.dp,
        color = LocalDevCaptionColors.current.divider,
      )
    }
    val error =
      when (prefs.modelAddError) {
        ModelAddError.NotFound -> stringResource(R.string.pref_model_not_found)
        ModelAddError.Unverified -> stringResource(R.string.pref_model_unverified)
        null -> null
      }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
      OutlinedTextField(
        value = prefs.modelIdInput,
        onValueChange = actions.onModelIdInput,
        label = { Text(stringResource(R.string.pref_model_id_label)) },
        placeholder = { Text(stringResource(R.string.pref_model_id_placeholder)) },
        singleLine = true,
        isError = error != null,
        shape = InputShape,
        modifier = Modifier.weight(1f).testTag("pref_model_id_input"),
      )
      Button(
        onClick = actions.onAddTypedModel,
        enabled = prefs.modelIdInput.isNotBlank(),
        modifier = Modifier.padding(start = 8.dp, top = 8.dp).testTag("pref_model_add"),
      ) {
        Text(stringResource(R.string.pref_model_add))
      }
    }
    if (error != null) {
      val bringIntoView = remember { BringIntoViewRequester() }
      LaunchedEffect(error) { bringIntoView.bringIntoView() }
      Text(
        error,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.bringIntoViewRequester(bringIntoView).testTag("pref_model_error"),
      )
    }
    if (prefs.catalogModels.isNotEmpty()) {
      Text(
        stringResource(R.string.pref_model_catalog_title),
        style = MaterialTheme.typography.labelLarge,
      )
      prefs.catalogModels.forEachIndexed { i, id ->
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text(id, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
          IconButton(
            onClick = { actions.onAddCatalogModel(id) },
            modifier = Modifier.testTag("pref_catalog_add_$i"),
          ) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.pref_model_add))
          }
        }
        HorizontalDivider(
          Modifier.testTag("pref_catalog_divider_$i"),
          thickness = 1.dp,
          color = LocalDevCaptionColors.current.divider,
        )
      }
    }
  }
}

@Composable
private fun CaptionSizeSection(prefs: PrefsState, actions: PrefsActions) {
  val range = AppSettings.CAPTION_SIZE_RANGE
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.pref_caption_title), style = MaterialTheme.typography.titleMedium)
    Slider(
      value = prefs.captionViSp.toFloat(),
      onValueChange = { actions.onCaptionSize(it.roundToInt()) },
      valueRange = range.first.toFloat()..range.last.toFloat(),
      steps = range.last - range.first - 1,
      modifier = Modifier.testTag("pref_caption_slider"),
    )
    Text(
      stringResource(R.string.pref_caption_value, prefs.captionViSp, prefs.captionEnSp),
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.testTag("pref_caption_value"),
    )
    Text(
      stringResource(R.string.pref_caption_preview_vi),
      fontSize = prefs.captionViSp.sp,
      fontWeight = FontWeight.Medium,
    )
    Text(
      stringResource(R.string.pref_caption_preview_en),
      fontSize = prefs.captionEnSp.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun LimitsSection(prefs: PrefsState, actions: PrefsActions) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.pref_limits_title), style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
      value = prefs.dailyCapInput,
      onValueChange = actions.onDailyCapInput,
      label = { Text(stringResource(R.string.pref_daily_cap)) },
      singleLine = true,
      isError = prefs.dailyCapError,
      supportingText = {
        if (prefs.dailyCapError) {
          Text(
            stringResource(R.string.pref_daily_cap_error),
            modifier = Modifier.testTag("pref_daily_cap_error"),
          )
        } else {
          Text(stringResource(R.string.pref_daily_cap_helper))
        }
      },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      shape = InputShape,
      modifier = Modifier.fillMaxWidth().testTag("pref_daily_cap"),
    )
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .toggleable(
            value = prefs.offlineOnly,
            role = Role.Switch,
            onValueChange = actions.onOfflineOnly,
          )
          .testTag("pref_offline_only"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(stringResource(R.string.pref_offline_only), style = MaterialTheme.typography.bodyLarge)
        Text(
          stringResource(R.string.pref_offline_only_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(checked = prefs.offlineOnly, onCheckedChange = null)
    }
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .toggleable(
            value = prefs.showLatency,
            role = Role.Switch,
            onValueChange = actions.onShowLatency,
          )
          .testTag("pref_show_latency"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(stringResource(R.string.pref_show_latency), style = MaterialTheme.typography.bodyLarge)
        Text(
          stringResource(R.string.pref_show_latency_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(checked = prefs.showLatency, onCheckedChange = null)
    }
    OutlinedButton(
      onClick = actions.onCopyLatencyLog,
      shape = CircleShape,
      modifier = Modifier.fillMaxWidth().testTag("pref_copy_latency"),
    ) {
      Text(stringResource(R.string.pref_copy_latency))
    }
    prefs.latencyCopiedLines?.let { count ->
      Text(
        if (count == 0) stringResource(R.string.pref_copy_latency_empty)
        else stringResource(R.string.pref_copy_latency_done, count),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("pref_copy_latency_result"),
      )
    }
  }
}

@Composable
private fun PackSection(pack: PackState, actions: PrefsActions) {
  val stateText =
    when (pack) {
      PackState.NotDownloaded -> stringResource(R.string.pack_not_downloaded)
      is PackState.Downloading -> stringResource(R.string.pack_downloading, pack.percent)
      PackState.Downloaded -> stringResource(R.string.pack_downloaded)
      PackState.WifiRequired -> stringResource(R.string.pack_wifi_required)
      PackState.Failed -> stringResource(R.string.pack_failed)
    }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.pack_section_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.pack_title), style = MaterialTheme.typography.bodyLarge)
    Text(
      stateText,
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

@Composable
private fun SpeechSourceSection(prefs: PrefsState, actions: PrefsActions) {
  val options =
    listOf(
      SpeechSource.AUTO to R.string.pref_speech_source_auto,
      SpeechSource.DEEPGRAM to R.string.pref_speech_source_deepgram,
      SpeechSource.SONIOX to R.string.pref_speech_source_soniox,
    )
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      stringResource(R.string.pref_speech_source_title),
      style = MaterialTheme.typography.titleMedium,
    )
    options.forEach { (source, label) ->
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(
              selected = source == prefs.speechSource,
              role = Role.RadioButton,
              onClick = { actions.onSpeechSource(source) },
            )
            .testTag("pref_speech_source_${source.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        RadioButton(selected = source == prefs.speechSource, onClick = null)
        Text(
          stringResource(label),
          modifier = Modifier.padding(start = 8.dp),
          style = MaterialTheme.typography.bodyLarge,
        )
      }
    }
  }
}
