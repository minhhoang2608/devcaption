package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SummaryRetry
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.StateFlow

private val headerDate = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

@Composable
fun TranscriptRoute(
  sessionId: Long,
  repository: SessionRepository,
  summaryRetry: SummaryRetry,
  onBack: () -> Unit,
  onDeleted: (Long) -> Unit,
  recordingSessionId: StateFlow<Long?> =
    (LocalContext.current.applicationContext as DevCaptionApp)
      .container
      .sessionRecordingObserver
      .recordingSessionId,
) {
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
          summaryRetry,
          recordingSessionId,
        ),
    )
  val state by vm.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  LaunchedEffect(vm) { vm.exportRequests.collect { TranscriptShare.share(context, it) } }
  TranscriptScreen(
    state,
    vm::onQueryChange,
    vm::rename,
    vm::export,
    onBack,
    onRetrySummary = vm::retrySummary,
    onDelete = { onDeleted(sessionId) },
  )
}

/** A stored session (mockup `Transcript`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptScreen(
  state: TranscriptUiState,
  onQueryChange: (String) -> Unit,
  onRename: (String) -> Unit,
  onExport: (ExportFormat) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  zone: ZoneId = ZoneId.systemDefault(),
  onRetrySummary: () -> Unit = {},
  onDelete: () -> Unit = {},
) {
  var renaming by rememberSaveable { mutableStateOf(false) }
  var exporting by rememberSaveable { mutableStateOf(false) }
  var menuOpen by rememberSaveable { mutableStateOf(false) }
  var confirmingDelete by rememberSaveable { mutableStateOf(false) }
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
        title = {
          Text(
            state.summary?.title.orEmpty(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("transcript_title"),
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("action_back")) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
          }
        },
        actions = {
          IconButton(
            onClick = { renaming = true },
            modifier = Modifier.testTag("transcript_rename"),
          ) {
            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.session_rename))
          }
          IconButton(
            onClick = { exporting = true },
            modifier = Modifier.testTag("transcript_export"),
          ) {
            Icon(painterResource(R.drawable.ic_share), stringResource(R.string.transcript_export))
          }
          if (state.canDelete) {
            Box {
              IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.testTag("transcript_more"),
              ) {
                Icon(
                  painterResource(R.drawable.ic_more_vert),
                  stringResource(R.string.session_delete),
                )
              }
              DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                // The menu is a popup window: the resource-id export of the shell does not reach
                // it.
                modifier = Modifier.semantics { testTagsAsResourceId = true },
              ) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.session_delete)) },
                  leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                  onClick = {
                    menuOpen = false
                    confirmingDelete = true
                  },
                  modifier = Modifier.testTag("transcript_delete"),
                )
              }
            }
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
          ),
      )
    },
  ) { padding ->
    Column(Modifier.padding(padding).fillMaxSize()) {
      state.summary?.let { SessionInfo(it, zone) }
      HistorySearchField(
        state.query,
        onQueryChange,
        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).testTag("transcript_search"),
        hint = stringResource(R.string.transcript_search_hint),
      )
      Captions(state, onRetrySummary)
    }
  }
  if (renaming)
    state.summary?.let {
      SessionRenameDialog(
        it.title,
        onSave = { title ->
          renaming = false
          onRename(title)
        },
        onDismiss = { renaming = false },
      )
    }
  if (confirmingDelete && state.canDelete)
    SessionDeleteDialog(
      onConfirm = {
        confirmingDelete = false
        onDelete()
      },
      onDismiss = { confirmingDelete = false },
    )
  if (exporting)
    TranscriptExportSheet(
      onExport = {
        exporting = false
        onExport(it)
      },
      onDismiss = { exporting = false },
    )
}

/** "22/12/2026 14:00 · 47 phút · 3 người nói" */
@Composable
private fun SessionInfo(session: SessionSummary, zone: ZoneId) {
  Text(
    listOf(
        headerDate.withZone(zone).format(Instant.ofEpochMilli(session.startedAtMillis)),
        SessionFormat.durationText(session.durationSec),
        stringResource(R.string.live_saved_speakers, session.speakerCount),
      )
      .joinToString(" · "),
    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp).testTag("transcript_header"),
  )
}

@Composable
private fun Captions(state: TranscriptUiState, onRetrySummary: () -> Unit) {
  val labelFormat = stringResource(R.string.live_speaker_label)
  val labels = remember(labelFormat) { SpeakerLabels(labelFormat) }
  LazyColumn(
    Modifier.fillMaxSize().testTag("transcript_list"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
  ) {
    if (state.summaryState.status != SummaryStatus.NONE || state.hasCaptions) {
      item(key = "summary") { TranscriptSummarySection(state.summaryState, onRetrySummary) }
    }
    itemsIndexed(state.segments, key = { _, segment -> segment.id }) { index, segment ->
      val speaker = segment.speakerIndex
      val name = state.speakerNames[speaker] ?: labels.label(speaker)
      TranscriptSegmentItem(
        segment,
        name,
        labels.avatarText(speaker, name),
        state.query,
        first = index == 0,
        last = index == state.segments.lastIndex,
      )
    }
  }
}

/** The AI summary above the captions; only the stored LLM text is ever shown here. */
@Composable
private fun TranscriptSummarySection(summary: SessionSummaryState, onRetry: () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  Column(
    Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("transcript_summary"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      stringResource(R.string.summary_title),
      style = MaterialTheme.typography.titleSmall,
      color = scheme.onSurface,
      modifier = Modifier.semantics { heading() },
    )
    if (summary.status == SummaryStatus.PENDING) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("transcript_summary_pending"),
      ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(
          stringResource(R.string.summary_pending),
          style = MaterialTheme.typography.bodyMedium,
          color = scheme.onSurfaceVariant,
        )
      }
    }
    val text = summary.text
    if (!text.isNullOrBlank()) {
      SummaryBody(
        text,
        color =
          if (summary.status == SummaryStatus.READY) scheme.onSurface else scheme.onSurfaceVariant,
        modifier = Modifier.testTag("transcript_summary_text"),
      )
    }
    if (summary.status == SummaryStatus.FAILED) {
      Text(
        stringResource(summary.errorReason.messageRes()),
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
        modifier = Modifier.testTag("transcript_summary_failed"),
      )
    }
    if (summary.status == SummaryStatus.FAILED) {
      OutlinedButton(onClick = onRetry, modifier = Modifier.testTag("transcript_summary_retry")) {
        Text(stringResource(R.string.summary_retry))
      }
    } else if (summary.status == SummaryStatus.NONE) {
      OutlinedButton(onClick = onRetry, modifier = Modifier.testTag("transcript_summary_create")) {
        Text(stringResource(R.string.summary_create))
      }
    }
  }
}
