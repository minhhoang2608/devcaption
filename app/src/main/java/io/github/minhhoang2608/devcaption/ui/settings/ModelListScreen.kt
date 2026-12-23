package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** "Model dịch". Shares the view model of Cài đặt; the free list loads when this screen opens. */
@Composable
fun ModelListRoute(vm: SettingsViewModel, modifier: Modifier = Modifier) {
  val state by vm.state.collectAsStateWithLifecycle()
  LaunchedEffect(vm) { vm.loadCatalog() }
  ModelListScreen(state.prefs, vm.prefsActions(), modifier)
}

/** The scrolling column of a sub-screen of Cài đặt. */
@Composable
fun SettingsSubScreenColumn(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier
      .fillMaxSize()
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
  )
}

/** The saved translation models in try order, a field to add one by ID, and the free list. */
@Composable
fun ModelListScreen(prefs: PrefsState, actions: PrefsActions, modifier: Modifier = Modifier) {
  val models = prefs.selectedModels
  SettingsSubScreenColumn(modifier.testTag("screen_settings_models")) {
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
        shape = MaterialTheme.shapes.small,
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
