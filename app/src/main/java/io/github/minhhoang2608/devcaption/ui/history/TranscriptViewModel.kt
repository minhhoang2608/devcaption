package io.github.minhhoang2608.devcaption.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.domain.SessionRepository
import io.github.minhhoang2608.devcaption.domain.SessionSummaryState
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SummaryRetry
import io.github.minhhoang2608.devcaption.domain.SummaryStatus
import io.github.minhhoang2608.devcaption.domain.TranscriptExporter
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TranscriptViewModel(
  private val sessionId: Long,
  private val repository: SessionRepository,
  private val labels: SpeakerLabels,
  private val meName: String,
  private val dateFormat: DateTimeFormatter,
  private val summaryRetry: SummaryRetry,
  recordingSessionId: StateFlow<Long?> = MutableStateFlow(null),
) : ViewModel() {
  private val query = MutableStateFlow("")
  private val exports = Channel<ExportRequest>(Channel.BUFFERED)

  val exportRequests: Flow<ExportRequest> = exports.receiveAsFlow()

  val state: StateFlow<TranscriptUiState> =
    combine(
        repository.session(sessionId),
        query.flatMapLatest { repository.searchSegments(sessionId, it) },
        query,
        repository.speakers(sessionId),
        repository.observeSummary(sessionId),
      ) { detail, segments, q, speakers, aiSummary ->
        TranscriptUiState(
          loading = false,
          summary = detail?.summary,
          query = q,
          segments = segments,
          missing = detail == null,
          summaryState = aiSummary ?: SessionSummaryState.NONE,
          hasCaptions = detail?.segments?.isNotEmpty() == true,
          speakerNames =
            speakers.keys.union(segments.map { it.speakerIndex }).associateWith {
              labels.displayName(it, speakers[it], meName)
            },
        )
      }
      .combine(recordingSessionId) { ui, recordingId ->
        ui.copy(canDelete = !ui.missing && !ui.loading && recordingId != sessionId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranscriptUiState())

  init {
    // A PENDING row with no active run (process killed) would spin forever: ask the coordinator
    // once, it ignores the call while a run is active. Never for READY, FAILED or NONE.
    viewModelScope.launch {
      val status = (repository.observeSummary(sessionId).first() ?: SessionSummaryState.NONE).status
      val detail = repository.session(sessionId).first()
      if (status == SummaryStatus.PENDING && detail?.segments?.isNotEmpty() == true) {
        summaryRetry.retry(sessionId)
      }
    }
  }

  fun onQueryChange(value: String) {
    query.value = value
  }

  /** One call per tap; the coordinator ignores it while a run is active. */
  fun retrySummary() = summaryRetry.retry(sessionId)

  fun rename(title: String) {
    val trimmed = title.trim()
    if (trimmed.isEmpty()) return
    viewModelScope.launch { repository.renameSession(sessionId, trimmed) }
  }

  /** Exports the full transcript, whatever the search box currently filters. */
  fun export(format: ExportFormat) {
    viewModelScope.launch {
      val detail = repository.session(sessionId).first() ?: return@launch
      val speakers = repository.speakers(sessionId).first()
      val speakerName = { index: Int -> labels.displayName(index, speakers[index], meName) }
      val aiSummary = repository.observeSummary(sessionId).first() ?: SessionSummaryState.NONE
      val content =
        when (format) {
          ExportFormat.Txt -> TranscriptExporter.toText(detail, speakerName, dateFormat, aiSummary)
          ExportFormat.Md ->
            TranscriptExporter.toMarkdown(detail, speakerName, dateFormat, aiSummary)
        }
      exports.send(ExportRequest(format, content, exportFileName(detail.summary.title, format.ext)))
    }
  }

  companion object {
    fun factory(
      sessionId: Long,
      repository: SessionRepository,
      labels: SpeakerLabels,
      meName: String,
      dateFormat: DateTimeFormatter,
      summaryRetry: SummaryRetry,
      recordingSessionId: StateFlow<Long?> = MutableStateFlow(null),
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        TranscriptViewModel(
          sessionId,
          repository,
          labels,
          meName,
          dateFormat,
          summaryRetry,
          recordingSessionId,
        )
      }
    }
  }
}
