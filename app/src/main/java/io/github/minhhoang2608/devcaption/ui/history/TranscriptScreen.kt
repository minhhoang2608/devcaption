package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import java.time.Instant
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
  TranscriptScreen(state, vm::onQueryChange, vm::rename, vm::export, onBack)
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
) {
  var renaming by rememberSaveable { mutableStateOf(false) }
  var exporting by rememberSaveable { mutableStateOf(false) }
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
      Captions(state)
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
        stringResource(
          R.string.session_duration,
          SessionFormat.durationMinutes(session.durationSec),
        ),
        stringResource(R.string.live_saved_speakers, session.speakerCount),
      )
      .joinToString(" · "),
    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp).testTag("transcript_header"),
  )
}

@Composable
private fun Captions(state: TranscriptUiState) {
  val labelFormat = stringResource(R.string.live_speaker_label)
  val labels = remember(labelFormat) { SpeakerLabels(labelFormat) }
  LazyColumn(
    Modifier.fillMaxSize().testTag("transcript_list"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
  ) {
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
