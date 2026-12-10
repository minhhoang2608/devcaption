package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R

@Composable
fun GlossaryRoute(modifier: Modifier = Modifier) {
  val app = LocalContext.current.applicationContext as DevCaptionApp
  val vm: GlossaryViewModel = viewModel(factory = GlossaryViewModel.factory(app.container))
  val state = vm.state.collectAsStateWithLifecycle().value
  val snackbarHostState = remember { SnackbarHostState() }
  val undoLabel = stringResource(R.string.glossary_undo)
  val deletedFormat = stringResource(R.string.glossary_deleted, "%s")
  LaunchedEffect(vm) {
    vm.effects.collect { effect ->
      if (effect is GlossaryEffect.ShowUndo) {
        val result =
          snackbarHostState.showSnackbar(
            message = deletedFormat.replace("%s", effect.entry.term),
            actionLabel = undoLabel,
            duration = SnackbarDuration.Short,
          )
        if (result == SnackbarResult.ActionPerformed) vm.onEvent(GlossaryEvent.Undo(effect.entry))
      }
    }
  }
  GlossaryScreen(state, snackbarHostState, vm::onEvent, modifier)
}

@Composable
fun GlossaryScreen(
  state: GlossaryUiState,
  snackbarHostState: SnackbarHostState,
  onEvent: (GlossaryEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize().testTag("screen_glossary")) {
    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = state.query,
          onValueChange = { onEvent(GlossaryEvent.QueryChanged(it)) },
          placeholder = { Text(stringResource(R.string.glossary_search_hint)) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("glossary_search"),
        )
        Button(
          onClick = { onEvent(GlossaryEvent.AddClicked) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("glossary_add"),
        ) {
          Text(stringResource(R.string.glossary_add))
        }
      }
      if (state.entries.isEmpty()) {
        Text(
          stringResource(R.string.glossary_empty),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(16.dp).testTag("glossary_empty"),
        )
      } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
          // No item key: a restored (undone) row must appear in place, not above the scroll anchor.
          items(state.entries) { entry ->
            GlossaryRow(
              entry = entry,
              onEdit = { onEvent(GlossaryEvent.EditClicked(entry)) },
              onDelete = { onEvent(GlossaryEvent.Delete(entry)) },
              modifier = Modifier.testTag("glossary_row_${entry.id}"),
            )
          }
        }
      }
    }
    SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    state.editor?.let { GlossaryEditorSheet(it, onEvent) }
  }
}
