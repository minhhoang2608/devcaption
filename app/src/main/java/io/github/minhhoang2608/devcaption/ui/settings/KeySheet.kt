package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import kotlinx.coroutines.launch

/** Changes and checks one key. "Lưu" also closes the sheet; the row then shows the new key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KeySheet(
  service: KeyService,
  section: KeySectionState,
  onInputChange: (String) -> Unit,
  onSave: () -> Unit,
  onCheck: () -> Unit,
  onClosed: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  ModalBottomSheet(onDismissRequest = onClosed, sheetState = sheetState) {
    KeySheetContent(
      service,
      section,
      onInputChange,
      onSave = {
        onSave()
        scope
          .launch { sheetState.hide() }
          .invokeOnCompletion { if (!sheetState.isVisible) onClosed() }
      },
      onCheck = onCheck,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeySheetContent(
  service: KeyService,
  section: KeySectionState,
  onInputChange: (String) -> Unit,
  onSave: () -> Unit,
  onCheck: () -> Unit,
) {
  val tag = service.tag()
  // Read here: the sheet is its own window with its own focus and keyboard.
  val focusManager = LocalFocusManager.current
  val keyboard = LocalSoftwareKeyboardController.current
  val closeKeyboard = {
    focusManager.clearFocus()
    keyboard?.hide()
  }
  Column(
    Modifier.fillMaxWidth()
      // The resource-id export of the shell does not reach this window.
      .semantics { testTagsAsResourceId = true }
      .testTag("key_sheet")
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      stringResource(service.titleRes),
      style = MaterialTheme.typography.titleLarge,
      modifier = Modifier.semantics { heading() },
    )
    FlowRow(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        section.masked?.let { stringResource(R.string.settings_key_saved, it) }
          ?: stringResource(R.string.settings_no_key),
        style = MaterialTheme.typography.bodyMedium,
        modifier =
          Modifier.align(Alignment.CenterVertically)
            .padding(end = 10.dp)
            .testTag("key_sheet_saved_$tag"),
      )
      // Without a key the line already says so.
      if (section.masked != null)
        section.status?.let {
          KeyStatusChip(
            it,
            Modifier.align(Alignment.CenterVertically),
            textModifier =
              Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("key_sheet_status_$tag"),
            withIcon = true,
          )
        }
    }
    section.result?.errorText()?.let {
      Text(
        it,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier =
          Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("key_result_$tag"),
      )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      val label = stringResource(R.string.settings_key_new)
      Text(label, style = MaterialTheme.typography.labelLarge)
      OutlinedTextField(
        value = section.input,
        onValueChange = onInputChange,
        placeholder = { Text(stringResource(R.string.settings_key_placeholder)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        shape = MaterialTheme.shapes.small,
        modifier =
          Modifier.fillMaxWidth().semantics { contentDescription = label }.testTag("key_input_$tag"),
      )
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilledTonalButton(
        onClick = {
          closeKeyboard()
          onCheck()
        },
        // The check is about the saved key, so not while another one is being typed.
        enabled = section.masked != null && !section.checking && section.input.isBlank(),
        shape = PillShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("key_check_$tag"),
      ) {
        if (section.checking)
          CircularProgressIndicator(
            Modifier.padding(end = 8.dp).size(16.dp).testTag("key_check_progress_$tag"),
            strokeWidth = 2.dp,
          )
        Text(stringResource(R.string.settings_check), textAlign = TextAlign.Center)
      }
      GradientPillButton(
        stringResource(R.string.settings_save),
        onClick = {
          closeKeyboard()
          onSave()
        },
        enabled = section.input.isNotBlank(),
        modifier = Modifier.weight(1f).testTag("key_save_$tag"),
      )
    }
  }
}

/** Null when the service accepted the key: the label says that already. */
@Composable
private fun CheckUi.errorText(): String? =
  when (this) {
    CheckUi.Valid -> null
    CheckUi.Invalid -> stringResource(R.string.key_invalid)
    CheckUi.NoNetwork -> stringResource(R.string.key_no_network)
    is CheckUi.Other ->
      if (code != null) stringResource(R.string.key_other_error, code, message)
      else stringResource(R.string.key_other_error_no_code, message)
  }
