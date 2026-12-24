package io.github.minhhoang2608.devcaption.ui.glossary

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.GlossaryEntry
import io.github.minhhoang2608.devcaption.ui.history.SwipeToDelete
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import io.github.minhhoang2608.devcaption.ui.nav.plusShellBottom
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

@Composable
fun GlossaryRoute(
  modifier: Modifier = Modifier,
  csvSheetOpen: Boolean = false,
  onCsvSheetDismiss: () -> Unit = {},
) {
  val app = LocalContext.current.applicationContext as DevCaptionApp
  val vm: GlossaryViewModel = viewModel(factory = GlossaryViewModel.factory(app.container))
  val state = vm.state.collectAsStateWithLifecycle().value
  val snackbarHostState = remember { SnackbarHostState() }
  val undoLabel = stringResource(R.string.glossary_undo)
  val deletedFormat = stringResource(R.string.glossary_deleted, "%s")
  val context = LocalContext.current
  LaunchedEffect(vm) {
    vm.effects.collect { effect ->
      when (effect) {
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
  // The view model closes the offer after its window, which cancels this effect and the snackbar.
  LaunchedEffect(state.undo) {
    val entry = state.undo ?: return@LaunchedEffect
    val result =
      snackbarHostState.showSnackbar(
        message = deletedFormat.replace("%s", entry.term),
        actionLabel = undoLabel,
        duration = SnackbarDuration.Indefinite,
      )
    vm.onEvent(
      if (result == SnackbarResult.ActionPerformed) GlossaryEvent.Undo
      else GlossaryEvent.UndoDismissed
    )
  }
  val draftMessage = stringResource(R.string.glossary_draft_unsaved)
  val reopenLabel = stringResource(R.string.glossary_draft_reopen)
  LaunchedEffect(state.draft) {
    if (state.draft == null) return@LaunchedEffect
    snackbarHostState.currentSnackbarData?.dismiss()
    val result =
      snackbarHostState.showSnackbar(
        message = draftMessage,
        actionLabel = reopenLabel,
        duration = SnackbarDuration.Indefinite,
      )
    vm.onEvent(
      if (result == SnackbarResult.ActionPerformed) GlossaryEvent.ReopenDraft
      else GlossaryEvent.DraftDismissed
    )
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
    csvSheetOpen = csvSheetOpen,
    onCsvSheetDismiss = onCsvSheetDismiss,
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
  csvSheetOpen: Boolean = false,
  onCsvSheetDismiss: () -> Unit = {},
  onImportClick: () -> Unit = {},
  onExportClick: () -> Unit = {},
) {
  val noResultQuery = state.noResultQuery
  var snackbarHeight by remember { mutableIntStateOf(0) }
  Box(modifier = modifier.fillMaxSize().testTag("screen_glossary").imePadding()) {
    Column(modifier = Modifier.fillMaxSize()) {
      GlossarySearchField(
        query = state.query,
        totalCount = state.totalCount,
        onQueryChange = { onEvent(GlossaryEvent.QueryChanged(it)) },
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
      )
      // Without a match the design has no filters, but one that hides the matches must stay.
      if (noResultQuery == null || state.filter != GlossaryFilter.ALL) {
        GlossaryFilterChips(state.filter, { onEvent(GlossaryEvent.FilterChanged(it)) })
      }
      if (noResultQuery != null) {
        GlossaryNoResult(
          query = noResultQuery,
          onAdd = { onEvent(GlossaryEvent.AddTermClicked(noResultQuery)) },
          modifier =
            Modifier.weight(1f)
              .padding(
                bottom =
                  with(LocalDensity.current) { snackbarHeight.toDp() } +
                    LocalShellBottomInset.current
              ),
        )
      } else {
        GlossaryList(state.entries, onEvent, Modifier.weight(1f).fillMaxWidth())
      }
    }
    // The snackbar is below the button in the same column, so it pushes the button up.
    Column(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(bottom = 14.dp + LocalShellBottomInset.current),
      horizontalAlignment = Alignment.End,
    ) {
      if (noResultQuery == null) {
        GlossaryGradientButton(
          stringResource(R.string.glossary_add),
          { onEvent(GlossaryEvent.AddClicked) },
          Modifier.padding(horizontal = 16.dp)
            .shadow(6.dp, PillShape)
            .heightIn(min = 56.dp)
            .testTag("glossary_add"),
        )
      }
      SnackbarHost(
        snackbarHostState,
        modifier = Modifier.fillMaxWidth().onSizeChanged { snackbarHeight = it.height },
      ) {
        GlossarySnackbar(it)
      }
    }
    state.editor?.let { GlossaryEditorSheet(it, onEvent) }
    if (csvSheetOpen) {
      GlossaryCsvSheet(
        totalCount = state.totalCount,
        onImport = {
          onCsvSheetDismiss()
          onImportClick()
        },
        onExport = {
          onCsvSheetDismiss()
          onExportClick()
        },
        onDismiss = onCsvSheetDismiss,
      )
    }
  }
}

@Composable
private fun GlossaryList(
  entries: List<GlossaryEntry>,
  onEvent: (GlossaryEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.testTag("glossary_list"),
    // The last row can be scrolled clear of the floating button.
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 84.dp).plusShellBottom(),
  ) {
    if (entries.isEmpty()) {
      item {
        Text(
          stringResource(R.string.glossary_empty),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 16.dp).testTag("glossary_empty"),
        )
      }
    }
    // No item key: a restored (undone) row must appear in place, not above the scroll anchor.
    itemsIndexed(entries) { index, entry ->
      SwipeToDelete(onDelete = { onEvent(GlossaryEvent.Delete(entry)) }) {
        GlossaryRow(
          entry = entry,
          onEdit = { onEvent(GlossaryEvent.EditClicked(entry)) },
          onDelete = { onEvent(GlossaryEvent.Delete(entry)) },
          isFirst = index == 0,
          isLast = index == entries.lastIndex,
          modifier = Modifier.testTag("glossary_row_${entry.id}"),
        )
      }
    }
  }
}
