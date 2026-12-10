package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyService

@Composable
fun SettingsRoute(modifier: Modifier = Modifier) {
  val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
  val state by vm.state.collectAsStateWithLifecycle()
  SettingsScreen(state, vm::onInputChange, vm::onSave, vm::onCheck, modifier)
}

@Composable
fun SettingsScreen(
  state: SettingsUiState,
  onInputChange: (KeyService, String) -> Unit,
  onSave: (KeyService) -> Unit,
  onCheck: (KeyService) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("screen_settings")
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    state.keys.forEach { (service, section) ->
      KeySection(service, section, onInputChange, onSave, onCheck)
    }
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
  val title =
    when (service) {
      KeyService.OPENROUTER -> R.string.settings_openrouter
      KeyService.DEEPGRAM -> R.string.settings_deepgram
      KeyService.SONIOX -> R.string.settings_key_hint
    }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
      OutlinedTextField(
        value = section.input,
        onValueChange = { onInputChange(service, it) },
        label = { Text(stringResource(R.string.settings_key_hint)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.weight(1f).testTag("key_input_$tag"),
      )
      Button(
        onClick = { onSave(service) },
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
      modifier = Modifier.testTag("key_masked_$tag"),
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
