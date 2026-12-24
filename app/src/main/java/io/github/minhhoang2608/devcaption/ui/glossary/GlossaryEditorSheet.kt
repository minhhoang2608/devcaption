package io.github.minhhoang2608.devcaption.ui.glossary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.SheetBottomTarget
import io.github.minhhoang2608.devcaption.ui.components.sheetBottomTarget
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

private val FieldShape = RoundedCornerShape(16.dp)
private val ChoiceShape = RoundedCornerShape(20.dp)

/** Adds a new entry or edits a stored one. Only the fields scroll, so "Lưu" is always visible. */
@Composable
fun GlossaryEditorSheet(editor: EditorState, onEvent: (GlossaryEvent) -> Unit) {
  val termFocus = remember { FocusRequester() }
  val error =
    when (editor.error) {
      EditorError.EMPTY_TERM -> stringResource(R.string.glossary_error_empty)
      EditorError.DUPLICATE_TERM -> stringResource(R.string.glossary_error_duplicate)
      null -> null
    }
  val editing = editor.id != 0L
  val saveTarget = remember { SheetBottomTarget() }
  GlossarySheet(onDismiss = { onEvent(GlossaryEvent.DismissEditor) }, bottomTarget = saveTarget) {
    // The field with the error may be scrolled away; focus brings it back.
    LaunchedEffect(error) { if (error != null) termFocus.requestFocus() }
    Column(
      Modifier.weight(1f, fill = false)
        .verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, top = 20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      GlossarySheetTitle(
        stringResource(
          if (editor.id == 0L) R.string.glossary_editor_add else R.string.glossary_editor_edit
        )
      )
      EditorField(
        label = stringResource(R.string.glossary_field_term),
        placeholder = stringResource(R.string.glossary_field_term_hint),
        value = editor.term,
        onValueChange = { onEvent(GlossaryEvent.TermChanged(it)) },
        errorText = error,
        modifier = Modifier.focusRequester(termFocus).testTag("editor_term"),
      )
      EditorField(
        label = stringResource(R.string.glossary_field_translation),
        placeholder = stringResource(R.string.glossary_field_translation_hint),
        value = editor.translation,
        onValueChange = { onEvent(GlossaryEvent.TranslationChanged(it)) },
        modifier = Modifier.testTag("editor_translation"),
      )
      KindChoice(editor.keepEnglish, { onEvent(GlossaryEvent.KeepEnglishChanged(it)) })
      EditorField(
        label = stringResource(R.string.glossary_field_note),
        placeholder = stringResource(R.string.glossary_field_note_hint),
        value = editor.note,
        onValueChange = { onEvent(GlossaryEvent.NoteChanged(it)) },
        singleLine = false,
        modifier = Modifier.testTag("editor_note"),
      )
    }
    GlossaryGradientButton(
      stringResource(R.string.glossary_save),
      { onEvent(GlossaryEvent.Save) },
      Modifier.padding(
          start = 20.dp,
          end = 20.dp,
          top = 14.dp,
          bottom = if (editing) 10.dp else 24.dp,
        )
        .fillMaxWidth()
        .let { if (editing) it else it.sheetBottomTarget(saveTarget) }
        .testTag("editor_save"),
      icon = null,
    )
    if (editing) {
      val colors = LocalDevCaptionColors.current
      Box(
        Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .sheetBottomTarget(saveTarget)
          .clip(PillShape)
          .background(colors.alert)
          .clickable(role = Role.Button) { onEvent(GlossaryEvent.DeleteEditing) }
          .testTag("editor_delete"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          stringResource(R.string.glossary_delete_term),
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
          color = colors.onAlert,
        )
      }
    }
  }
}

/** The label belongs to the field: TalkBack reads both together and a tap on it gives focus. */
@Composable
private fun EditorField(
  label: String,
  placeholder: String,
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  errorText: String? = null,
  singleLine: Boolean = true,
) {
  val scheme = MaterialTheme.colorScheme
  val textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp)
  BasicTextField(
    value = value,
    onValueChange = onValueChange,
    singleLine = singleLine,
    maxLines = if (singleLine) 1 else 4,
    textStyle = textStyle.copy(color = scheme.onSurface),
    cursorBrush = SolidColor(scheme.primary),
    keyboardOptions =
      if (singleLine) KeyboardOptions(imeAction = ImeAction.Next) else KeyboardOptions.Default,
    modifier =
      modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        if (errorText != null) error(errorText)
      },
    decorationBox = { field ->
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
        Box(
          Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .border(1.5.dp, if (errorText != null) scheme.error else scheme.outline, FieldShape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (value.isEmpty()) {
            Text(placeholder, style = textStyle, color = scheme.onSurfaceVariant)
          }
          field()
        }
        if (errorText != null) {
          Text(
            errorText,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.error,
            modifier = Modifier.testTag("editor_error"),
          )
        }
      }
    },
  )
}

/** "Giữ EN" or "Dịch VI", each with an example of the result. */
@Composable
private fun KindChoice(keepEnglish: Boolean, onChange: (Boolean) -> Unit) {
  val keepEn: @Composable (Modifier) -> Unit = {
    KindOption(
      stringResource(R.string.glossary_keep_en),
      stringResource(R.string.glossary_keep_en_example),
      keepEnglish,
      { onChange(true) },
      it.testTag("editor_keep_en"),
    )
  }
  val translateVi: @Composable (Modifier) -> Unit = {
    KindOption(
      stringResource(R.string.glossary_translate_vi),
      stringResource(R.string.glossary_translate_vi_example),
      !keepEnglish,
      { onChange(false) },
      it.testTag("editor_translate_vi"),
    )
  }
  // Side by side, large text would break inside the words.
  if (LocalDensity.current.fontScale >= 1.5f) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      keepEn(Modifier.fillMaxWidth())
      translateVi(Modifier.fillMaxWidth())
    }
  } else {
    Row(
      Modifier.height(IntrinsicSize.Min).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      keepEn(Modifier.weight(1f).fillMaxHeight())
      translateVi(Modifier.weight(1f).fillMaxHeight())
    }
  }
}

@Composable
private fun KindOption(
  label: String,
  example: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val colors = LocalDevCaptionColors.current
  val contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface
  Row(
    modifier
      .heightIn(min = 64.dp)
      .clip(ChoiceShape)
      .drawBehind {
        if (selected) {
          val (start, end) = cssGradientLine(100f, size)
          drawRect(
            Brush.linearGradient(listOf(scheme.primaryContainer, colors.containerAlt), start, end)
          )
        } else {
          drawRect(colors.codeBg)
        }
      }
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) { GlossaryOptionText(label, example, contentColor) }
    if (selected) {
      Icon(
        painterResource(R.drawable.ic_check),
        contentDescription = null,
        Modifier.size(24.dp),
        contentColor,
      )
    }
  }
}

/** The bold first line and the smaller second line of an option in a sheet. */
@Composable
internal fun GlossaryOptionText(label: String, detail: String, color: Color) {
  Text(
    label,
    style = MaterialTheme.typography.bodyMedium,
    fontWeight = FontWeight.Bold,
    color = color,
  )
  Text(detail, style = MaterialTheme.typography.bodyMedium, fontSize = 14.sp, color = color)
}
