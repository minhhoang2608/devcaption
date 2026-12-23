package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val headerDate = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

@Composable
fun TranscriptRoute(sessionId: Long, repository: SessionRepository, onBack: () -> Unit) {
  val labels = SpeakerLabels(stringResource(R.string.live_speaker_label))
  val meName = stringResource(R.string.live_speaker_me)
  val vm: TranscriptViewModel =
    viewModel(
      key = "transcript-$sessionId",
      factory =
        TranscriptViewModel.factory(
          sessionId,
          repository,
          labels,
          meName,
          headerDate.withZone(ZoneId.systemDefault()),
        ),
    )
  val state by vm.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  LaunchedEffect(vm) { vm.exportRequests.collect { TranscriptShare.share(context, it) } }
  TranscriptScreen(state, vm::onQueryChange, vm::export, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptScreen(
  state: TranscriptUiState,
  onQueryChange: (String) -> Unit,
  onExport: (ExportFormat) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  zone: ZoneId = ZoneId.systemDefault(),
) {
  val labels = SpeakerLabels(stringResource(R.string.live_speaker_label))
  var menuOpen by remember { mutableStateOf(false) }
  Scaffold(
    modifier =
      modifier
        .semantics {
          testTagsAsResourceId = true
          contentDescription = "session:${state.summary?.id}"
        }
        .testTag("screen_transcript"),
    containerColor = Color.Transparent,
    topBar = {
      TopAppBar(
        title = { Text(state.summary?.title.orEmpty()) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("action_back")) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
          }
        },
        actions = {
          IconButton(
            onClick = { menuOpen = true },
            modifier = Modifier.testTag("transcript_export"),
          ) {
            Icon(painterResource(R.drawable.ic_share), stringResource(R.string.transcript_export))
          }
          DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            // The menu is a popup window: the screen's resource-id export does not reach it.
            modifier = Modifier.semantics { testTagsAsResourceId = true },
          ) {
            ExportFormat.entries.forEach { format ->
              DropdownMenuItem(
                text = { Text(stringResource(format.label())) },
                onClick = {
                  menuOpen = false
                  onExport(format)
                },
                modifier = Modifier.testTag("transcript_export_${format.ext}"),
              )
            }
          }
        },
      )
    },
  ) { padding ->
    Column(Modifier.padding(padding).fillMaxSize()) {
      state.summary?.let { s ->
        Text(
          headerDate.withZone(zone).format(java.time.Instant.ofEpochMilli(s.startedAtMillis)) +
            " · " +
            io.github.minhhoang2608.devcaption.domain.TranscriptExporter.duration(s.durationSec),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier =
            Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp).testTag("transcript_header"),
        )
      }
      OutlinedTextField(
        value = state.query,
        onValueChange = onQueryChange,
        label = { Text(stringResource(R.string.history_search)) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp)
            .testTag("transcript_search"),
      )
      LazyColumn(Modifier.fillMaxSize()) {
        items(state.segments, key = { it.id }) {
          TranscriptSegmentItem(
            it,
            state.speakerNames[it.speakerIndex] ?: labels.label(it.speakerIndex),
          )
        }
      }
    }
  }
}

private fun ExportFormat.label() =
  when (this) {
    ExportFormat.Txt -> R.string.transcript_export_txt
    ExportFormat.Md -> R.string.transcript_export_md
  }
