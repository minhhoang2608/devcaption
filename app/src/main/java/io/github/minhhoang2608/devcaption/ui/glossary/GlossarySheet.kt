package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.SheetBottomTarget
import io.github.minhhoang2608.devcaption.ui.components.rememberKeyboardAwareSheet
import io.github.minhhoang2608.devcaption.ui.components.rememberKeyboardClearancePx
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

/** The bottom sheet of the design. It stays between the status bar and the keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlossarySheet(
  onDismiss: () -> Unit,
  bottomTarget: SheetBottomTarget? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  // Half open, the sheet would hide its last button.
  val sheet = rememberKeyboardAwareSheet(onDismiss)
  ModalBottomSheet(
    onDismissRequest = sheet.onDismissRequest,
    modifier = Modifier.statusBarsPadding(),
    sheetState = sheet.sheetState,
    dragHandle = null,
    contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
  ) {
    val clearancePx = rememberKeyboardClearancePx(sheet, bottomTarget)
    Column(
      // The sheet is its own window: the shell's resource-id export does not reach it.
      Modifier.fillMaxWidth()
        .semantics { testTagsAsResourceId = true }
        .padding(bottom = with(LocalDensity.current) { clearancePx.toDp() }),
      content = content,
    )
  }
}

@Composable
internal fun GlossarySheetTitle(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.titleLarge,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.semantics { heading() },
  )
}

/** The ⋮ menu of the tab: import and export of the whole glossary. */
@Composable
internal fun GlossaryCsvSheet(
  totalCount: Int,
  onImport: () -> Unit,
  onExport: () -> Unit,
  onDismiss: () -> Unit,
) {
  GlossarySheet(onDismiss) {
    Column(
      Modifier.verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      GlossarySheetTitle(stringResource(R.string.glossary_sheet_title))
      CsvAction(
        stringResource(R.string.glossary_import),
        stringResource(R.string.glossary_import_hint),
        onImport,
        Modifier.testTag("glossary_import"),
      )
      CsvAction(
        stringResource(R.string.glossary_export),
        stringResource(R.string.glossary_export_hint, totalCount),
        onExport,
        Modifier.testTag("glossary_export"),
      )
    }
  }
}

@Composable
private fun CsvAction(
  label: String,
  hint: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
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
    GlossaryOptionText(label, hint, MaterialTheme.colorScheme.onSurface)
  }
}
