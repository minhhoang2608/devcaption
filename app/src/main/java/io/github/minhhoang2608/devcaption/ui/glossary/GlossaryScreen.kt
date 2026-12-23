package io.github.minhhoang2608.devcaption.ui.glossary

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R

@Composable
fun GlossaryRoute(onTopBarChip: (String) -> Unit = {}, modifier: Modifier = Modifier) {
  val app = LocalContext.current.applicationContext as DevCaptionApp
  val vm: GlossaryViewModel = viewModel(factory = GlossaryViewModel.factory(app.container))
  val state = vm.state.collectAsStateWithLifecycle().value
  val snackbarHostState = remember { SnackbarHostState() }
  val undoLabel = stringResource(R.string.glossary_undo)
  val deletedFormat = stringResource(R.string.glossary_deleted, "%s")
  val context = LocalContext.current
  val countChip = stringResource(R.string.glossary_count_chip, state.totalCount)
  LaunchedEffect(countChip) { onTopBarChip(countChip) }
  LaunchedEffect(vm) {
    vm.effects.collect { effect ->
      when (effect) {
        is GlossaryEffect.ShowUndo -> {
          val result =
            snackbarHostState.showSnackbar(
              message = deletedFormat.replace("%s", effect.entry.term),
              actionLabel = undoLabel,
              duration = SnackbarDuration.Short,
            )
          if (result == SnackbarResult.ActionPerformed) vm.onEvent(GlossaryEvent.Undo(effect.entry))
        }
        is GlossaryEffect.ImportDone ->
          snackbarHostState.showSnackbar(importMessage(context, effect))
        is GlossaryEffect.ExportDone ->
          snackbarHostState.showSnackbar(
            context.getString(R.string.glossary_export_done, effect.count)
          )
        GlossaryEffect.ImportFailed ->
          snackbarHostState.showSnackbar(context.getString(R.string.glossary_import_failed))
        GlossaryEffect.ExportFailed ->
          snackbarHostState.showSnackbar(context.getString(R.string.glossary_export_failed))
      }
    }
  }
  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      vm.onEvent(GlossaryEvent.ImportFilePicked(uri?.toString()))
    }
  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      vm.onEvent(GlossaryEvent.ExportFilePicked(uri?.toString()))
    }
  val exportName = stringResource(R.string.glossary_export_file_name)
  GlossaryScreen(
    state,
    snackbarHostState,
    vm::onEvent,
    modifier,
    onImportClick = {
      importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
    },
    onExportClick = { exportLauncher.launch(exportName) },
  )
}

internal fun importMessage(context: Context, e: GlossaryEffect.ImportDone): String {
  var msg = context.getString(R.string.glossary_import_done, e.total, e.updated)
  if (e.skipped > 0) msg += context.getString(R.string.glossary_import_skipped_suffix, e.skipped)
  return msg
}

@Composable
fun GlossaryScreen(
  state: GlossaryUiState,
  snackbarHostState: SnackbarHostState,
  onEvent: (GlossaryEvent) -> Unit,
  modifier: Modifier = Modifier,
  onImportClick: () -> Unit = {},
  onExportClick: () -> Unit = {},
) {
  Box(modifier = modifier.fillMaxSize().testTag("screen_glossary")) {
    Column(modifier = Modifier.fillMaxSize()) {
      OutlinedTextField(
        value = state.query,
        onValueChange = { onEvent(GlossaryEvent.QueryChanged(it)) },
        placeholder = { Text(stringResource(R.string.glossary_search_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp)
            .testTag("glossary_search"),
      )
      if (state.entries.isEmpty()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          Text(
            stringResource(R.string.glossary_empty),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
              Modifier.padding(horizontal = 14.dp, vertical = 16.dp).testTag("glossary_empty"),
          )
        }
      } else {
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GlossaryActionPill(
          stringResource(R.string.glossary_add),
          { onEvent(GlossaryEvent.AddClicked) },
          "glossary_add",
          Modifier.weight(1f),
        )
        GlossaryActionPill(
          stringResource(R.string.glossary_import),
          onImportClick,
          "glossary_import",
          Modifier.weight(1f),
        )
        GlossaryActionPill(
          stringResource(R.string.glossary_export),
          onExportClick,
          "glossary_export",
          Modifier.weight(1f),
        )
      }
    }
    SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    state.editor?.let { GlossaryEditorSheet(it, onEvent) }
  }
}

@Composable
private fun GlossaryActionPill(
  label: String,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = 48.dp).testTag(tag),
    shape = RoundedCornerShape(50),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors =
      ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    contentPadding = PaddingValues(horizontal = 10.dp),
  ) {
    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
  }
}
