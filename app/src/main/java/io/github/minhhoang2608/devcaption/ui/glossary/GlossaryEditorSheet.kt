package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlossaryEditorSheet(editor: EditorState, onEvent: (GlossaryEvent) -> Unit) {
  ModalBottomSheet(onDismissRequest = { onEvent(GlossaryEvent.DismissEditor) }) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          // The sheet is its own window: the shell's resource-id export does not reach it.
          .semantics { testTagsAsResourceId = true }
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = editor.term,
        onValueChange = { onEvent(GlossaryEvent.TermChanged(it)) },
        label = { Text(stringResource(R.string.glossary_field_term)) },
        singleLine = true,
        isError = editor.error != null,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().testTag("editor_term"),
      )
      editor.error?.let {
        Text(
          stringResource(
            if (it == EditorError.EMPTY_TERM) R.string.glossary_error_empty
            else R.string.glossary_error_duplicate
          ),
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.testTag("editor_error"),
        )
      }
      OutlinedTextField(
        value = editor.translation,
        onValueChange = { onEvent(GlossaryEvent.TranslationChanged(it)) },
        label = { Text(stringResource(R.string.glossary_field_translation)) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().testTag("editor_translation"),
      )
      OutlinedTextField(
        value = editor.note,
        onValueChange = { onEvent(GlossaryEvent.NoteChanged(it)) },
        label = { Text(stringResource(R.string.glossary_field_note)) },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().testTag("editor_note"),
      )
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = editor.keepEnglish,
          onClick = { onEvent(GlossaryEvent.KeepEnglishChanged(true)) },
          shape = SegmentedButtonDefaults.itemShape(0, 2),
          modifier = Modifier.heightIn(min = 48.dp).testTag("editor_keep_en"),
        ) {
          Text(stringResource(R.string.glossary_keep_en))
        }
        SegmentedButton(
          selected = !editor.keepEnglish,
          onClick = { onEvent(GlossaryEvent.KeepEnglishChanged(false)) },
          shape = SegmentedButtonDefaults.itemShape(1, 2),
          modifier = Modifier.heightIn(min = 48.dp).testTag("editor_translate_vi"),
        ) {
          Text(stringResource(R.string.glossary_translate_vi))
        }
      }
      Button(
        onClick = { onEvent(GlossaryEvent.Save) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("editor_save"),
      ) {
        Text(stringResource(R.string.glossary_save))
      }
    }
  }
}
