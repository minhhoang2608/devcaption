package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import java.time.ZoneId

@Composable
fun SessionList(
  state: SessionsUiState,
  onQueryChange: (String) -> Unit,
  onRename: (Long, String) -> Unit,
  onOpen: (Long) -> Unit,
  modifier: Modifier = Modifier,
  zone: ZoneId = ZoneId.systemDefault(),
) {
  var renaming by remember { mutableStateOf<SessionSummary?>(null) }
  Column(modifier.fillMaxSize()) {
    OutlinedTextField(
      value = state.query,
      onValueChange = onQueryChange,
      placeholder = { Text(stringResource(R.string.history_search)) },
      singleLine = true,
      shape = RoundedCornerShape(10.dp),
      modifier =
        Modifier.fillMaxWidth()
          .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp)
          .testTag("sessions_search"),
    )
    LazyColumn(Modifier.fillMaxSize().testTag("sessions_list")) {
      items(state.sessions, key = { it.id }) { s ->
        SessionRow(s, zone, onOpen = { onOpen(s.id) }, onRename = { renaming = s })
        RowDivider(Modifier.testTag("session_divider_${s.id}"))
      }
    }
  }
  renaming?.let { s ->
    RenameDialog(
      initial = s.title,
      onDismiss = { renaming = null },
      onSave = {
        onRename(s.id, it)
        renaming = null
      },
    )
  }
}

@Composable
private fun SessionRow(s: SessionSummary, zone: ZoneId, onOpen: () -> Unit, onRename: () -> Unit) {
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  // A flat row like Thuật ngữ; the clickable row merges its children, as the card did before.
  Box(Modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("session_item_${s.id}")) {
    Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(
        Modifier.weight(1f).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        // Own tag: the card merges its children, so its node carries the id but not the title text.
        Text(
          s.title,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.testTag("session_title_${s.id}"),
        )
        Text(
          "${SessionFormat.startTime(s.startedAtMillis, zone)} · " +
            stringResource(R.string.session_duration, SessionFormat.durationMinutes(s.durationSec)),
          fontSize = 12.sp,
          color = muted,
        )
        Text(
          stringResource(R.string.session_counts, s.llmCalls, s.offlineCalls),
          fontSize = 12.sp,
          color = muted,
        )
      }
      IconButton(onClick = onRename, modifier = Modifier.testTag("session_rename_${s.id}")) {
        Icon(
          painterResource(R.drawable.ic_edit),
          stringResource(R.string.session_rename),
          tint = muted,
        )
      }
    }
  }
}

@Composable
private fun RenameDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
  // Opens focused with the whole title selected, so typing replaces it wherever a tap would have
  // put the cursor.
  var value by remember {
    mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
  }
  val focus = remember { FocusRequester() }
  AlertDialog(
    // The dialog is its own window: the shell's resource-id export does not reach it.
    modifier = Modifier.semantics { testTagsAsResourceId = true },
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.session_rename)) },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSave(value.text) }),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.focusRequester(focus).testTag("session_rename_field"),
      )
      LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(value.text) },
        modifier = Modifier.testTag("session_rename_save"),
      ) {
        Text(stringResource(R.string.session_save))
      }
    },
  )
}
