package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton

/** "Thêm model". Open while [PrefsState.modelSheetOpen]; the view model closes it after an add. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelAddSheet(kind: ModelListKind, prefs: PrefsState, actions: PrefsActions) {
  val open = prefs.modelSheetOpen
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  // Stays true until the sheet has slid out.
  var shown by remember { mutableStateOf(open) }
  LaunchedEffect(open) {
    if (open) shown = true
    else if (shown)
      try {
        sheetState.hide()
      } finally {
        shown = false
      }
  }
  if (shown)
    ModalBottomSheet(onDismissRequest = { actions.onModelSheet(false) }, sheetState = sheetState) {
      ModelAddSheetContent(kind, prefs, actions)
    }
}

/** Adds a model by its ID or from the free list of OpenRouter. */
@Composable
internal fun ModelAddSheetContent(kind: ModelListKind, prefs: PrefsState, actions: PrefsActions) {
  // Read here: the sheet is its own window with its own focus and keyboard.
  val focusManager = LocalFocusManager.current
  val keyboard = LocalSoftwareKeyboardController.current
  Column(
    Modifier.fillMaxWidth()
      // The resource-id export of the shell does not reach this window.
      .semantics { testTagsAsResourceId = true }
      .testTag("model_sheet")
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      stringResource(R.string.settings_model_add),
      style = MaterialTheme.typography.titleLarge,
      modifier = Modifier.semantics { heading() },
    )
    val error = prefs.modelAddError?.text()
    OutlinedTextField(
      value = prefs.modelIdInput,
      onValueChange = actions.onModelIdInput,
      label = { Text(stringResource(R.string.pref_model_id_label)) },
      placeholder = { Text(stringResource(R.string.pref_model_id_placeholder)) },
      singleLine = true,
      isError = error != null,
      shape = MaterialTheme.shapes.small,
      modifier = Modifier.fillMaxWidth().testTag("pref_model_id_input"),
    )
    if (error != null) {
      // A model picked at the end of the free list can fail too.
      val bringIntoView = remember { BringIntoViewRequester() }
      LaunchedEffect(error) { bringIntoView.bringIntoView() }
      Text(
        error,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier =
          Modifier.bringIntoViewRequester(bringIntoView)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("pref_model_error"),
      )
    }
    GradientPillButton(
      stringResource(R.string.pref_model_add),
      onClick = {
        focusManager.clearFocus()
        keyboard?.hide()
        actions.onAddTypedModel(kind)
      },
      enabled = prefs.modelIdInput.isNotBlank(),
      modifier = Modifier.fillMaxWidth().testTag("pref_model_add"),
    )
    val catalog = prefs.catalog(kind)
    if (catalog.isNotEmpty())
      Column {
        Text(
          stringResource(R.string.pref_model_catalog_title),
          style = MaterialTheme.typography.titleSmall,
          modifier = Modifier.padding(top = 6.dp, bottom = 4.dp).semantics { heading() },
        )
        catalog.forEachIndexed { i, id ->
          if (i > 0) SettingsDivider(Modifier.testTag("pref_catalog_divider_$i"))
          CatalogRow(id, { actions.onAddCatalogModel(id, kind) }, "pref_catalog_add_$i")
        }
      }
  }
}

@Composable
private fun CatalogRow(id: String, onAdd: () -> Unit, tag: String) {
  Row(
    Modifier.fillMaxWidth()
      .clickable(
        onClickLabel = stringResource(R.string.pref_model_add),
        role = Role.Button,
        onClick = onAdd,
      )
      .heightIn(min = 48.dp)
      .padding(vertical = 10.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(id, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    Icon(
      painterResource(R.drawable.ic_add),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
    )
  }
}

@Composable
private fun ModelAddError.text(): String =
  stringResource(
    when (this) {
      ModelAddError.NotFound -> R.string.pref_model_not_found
      ModelAddError.Unverified -> R.string.pref_model_unverified
      ModelAddError.AlreadyInList -> R.string.pref_model_duplicate
      ModelAddError.ListFull -> R.string.settings_vision_models_max
    }
  )
