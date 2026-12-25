package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Creates, retries and regenerates a session's summary. [scope] must outlive the screens (the app
 * scope), so closing the sheet or leaving the app never cancels a run. Only one run per session is
 * active at a time; a trigger during a run runs once more afterwards, and only when the transcript
 * changed in between.
 */
class SessionSummaryCoordinator(
  private val repository: SessionRepository,
  private val summarizer: SessionSummarizer,
  private val scope: CoroutineScope,
) {
  private val lock = Mutex()
  private val active = mutableSetOf<Long>()
  private val dirty = mutableSetOf<Long>()

  /** Call after a session was stopped and saved. Returns at once. */
  fun onSessionStopped(sessionId: Long) {
    scope.launch { trigger(sessionId) }
  }

  /**
   * Tries again after a failure, or when no summary exists yet (also a PENDING row left by a killed
   * process). Does nothing for a READY summary, a running one, or a session without captions.
   */
  fun retry(sessionId: Long) {
    scope.launch {
      val detail = repository.session(sessionId).first() ?: return@launch
      if (detail.segments.isEmpty()) return@launch
      val status = repository.observeSummary(sessionId).first()?.status ?: SummaryStatus.NONE
      val stale = status == SummaryStatus.PENDING && lock.withLock { sessionId !in active }
      if (status == SummaryStatus.FAILED || status == SummaryStatus.NONE || stale) {
        trigger(sessionId)
      }
    }
  }

  private suspend fun trigger(id: Long) {
    val mine =
      lock.withLock {
        if (id in active) {
          dirty += id
          false
        } else {
          active += id
          true
        }
      }
    if (!mine) return
    try {
      var lastSignature: List<Pair<Long, String>>? = null
      while (true) {
        val detail = repository.session(id).first()
        val signature = detail?.segments?.map { it.id to it.textEn }
        if (detail != null && detail.segments.isNotEmpty() && signature != lastSignature) {
          lastSignature = signature
          summarize(detail)
        }
        val again = lock.withLock { dirty.remove(id).also { if (!it) active -= id } }
        if (!again) return
      }
    } catch (e: Throwable) {
      lock.withLock {
        active -= id
        dirty -= id
      }
      throw e
    }
  }

  private suspend fun summarize(detail: SessionDetail) {
    val id = detail.summary.id
    repository.setSummaryPending(id)
    try {
      when (val result = summarizer.summarize(detail)) {
        is SummarizeResult.Success ->
          repository.saveSummary(id, SummaryEmptyGroups.drop(result.text))
        is SummarizeResult.Failure -> repository.saveSummaryFailure(id, result.reason)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      repository.saveSummaryFailure(id, SummaryFailure.API_ERROR)
    }
  }
}
