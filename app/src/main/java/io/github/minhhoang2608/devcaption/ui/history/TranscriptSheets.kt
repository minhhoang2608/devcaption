package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

/** "Xuất transcript" (mockup `TranscriptExport`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TranscriptExportSheet(onExport: (ExportFormat) -> Unit, onDismiss: () -> Unit) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    modifier = Modifier.statusBarsPadding(),
    // Half open, the sheet would hide its last button.
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    dragHandle = null,
    contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
  ) {
    Column(
      Modifier.fillMaxWidth()
        // The sheet is its own window: the shell's resource-id export does not reach it.
        .semantics { testTagsAsResourceId = true }
        .testTag("transcript_export_sheet")
        .verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        stringResource(R.string.transcript_export_title),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
      )
      ExportFormat.entries.forEach { format ->
        ExportOption(format, Modifier.testTag("transcript_export_${format.ext}")) {
          onExport(format)
        }
      }
    }
  }
}

@Composable
private fun ExportOption(format: ExportFormat, modifier: Modifier, onClick: () -> Unit) {
  val (label, hint) =
    when (format) {
      ExportFormat.Txt -> R.string.transcript_export_txt to R.string.transcript_export_txt_hint
      ExportFormat.Md -> R.string.transcript_export_md to R.string.transcript_export_md_hint
    }
  val ink = MaterialTheme.colorScheme.onSurface
  Column(
    modifier
      .fillMaxWidth()
      .heightIn(min = 64.dp)
      .clip(RoundedCornerShape(20.dp))
      .background(LocalDevCaptionColors.current.codeBg)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      stringResource(label),
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = FontWeight.Bold,
      color = ink,
    )
    Text(
      stringResource(hint),
      style = MaterialTheme.typography.bodyMedium,
      fontSize = 14.sp,
      color = ink,
    )
  }
}

/** "Đổi tên phiên" (mockup `TranscriptRename`). An empty title can't be saved. */
@Composable
internal fun SessionRenameDialog(
  currentTitle: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) { SessionRenameContent(currentTitle, onSave, onDismiss) }
}

@Composable
internal fun SessionRenameContent(
  currentTitle: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  // Opens focused with the whole title selected, so typing replaces it.
  var value by
    rememberSaveable(stateSaver = TextFieldValue.Saver) {
      mutableStateOf(TextFieldValue(currentTitle, selection = TextRange(0, currentTitle.length)))
    }
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
  val canSave = value.text.isNotBlank()
  val scheme = MaterialTheme.colorScheme
  val title = stringResource(R.string.session_rename_title)
  val label = stringResource(R.string.session_rename_field)
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        // The dialog is its own window: the shell's resource-id export does not reach it.
        .semantics {
          testTagsAsResourceId = true
          paneTitle = title
        }
        .testTag("session_rename_dialog"),
    shape = MaterialTheme.shapes.large,
    color = scheme.surface,
    contentColor = scheme.onSurface,
  ) {
    // Scrolls, so the buttons stay reachable with a large font above the keyboard.
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
      )
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
          value = value,
          onValueChange = { value = it },
          placeholder = { Text(currentTitle) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(value.text) }),
          shape = MaterialTheme.shapes.small,
          modifier =
            Modifier.fillMaxWidth()
              .focusRequester(focus)
              .semantics { contentDescription = label }
              .testTag("session_rename_field"),
        )
      }
      Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onDismiss,
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .heightIn(min = 48.dp)
              .testTag("session_rename_cancel"),
          shape = PillShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = LocalDevCaptionColors.current.codeBg,
              contentColor = scheme.onSurface,
            ),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Text(stringResource(R.string.session_cancel), textAlign = TextAlign.Center)
        }
        GradientPillButton(
          stringResource(R.string.session_save),
          onClick = { onSave(value.text) },
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("session_rename_save"),
          enabled = canSave,
        )
      }
    }
  }
}

/** "Xoá phiên này?" – the transcript and its summary leave the phone only after "Xoá". */
@Composable
internal fun SessionDeleteDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.session_delete_title)) },
    text = { Text(stringResource(R.string.session_delete_text)) },
    confirmButton = {
      TextButton(onClick = onConfirm, modifier = Modifier.testTag("session_delete_confirm")) {
        Text(stringResource(R.string.session_delete_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.testTag("session_delete_cancel")) {
        Text(stringResource(R.string.session_cancel))
      }
    },
    // The dialog is its own window: the shell's resource-id export does not reach it.
    modifier = Modifier.semantics { testTagsAsResourceId = true }.testTag("session_delete_dialog"),
  )
}
