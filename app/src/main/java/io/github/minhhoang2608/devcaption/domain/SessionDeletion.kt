package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Deletes a live session in two steps: [hide] takes it out of every list at once, and after
 * [undoMillis] the hidden session is removed for good. [undo] within that time brings it back
 * unchanged. The timer runs in [scope] (the app scope), so leaving a screen never loses the commit.
 * Only the newest hide can be undone: hiding another session commits the earlier one at once.
 * [commitPending] removes sessions whose hide was never committed (the app died); call it at start.
 * Translation history and the glossary are never touched.
 */
class SessionDeletion(
  private val repository: SessionRepository,
  private val recordingSessionId: StateFlow<Long?>,
  private val undoMillis: Long,
  private val scope: CoroutineScope,
) {
  private val lock = Mutex()
  private var pendingId: Long? = null
  private var timer: Job? = null

  /**
   * Hides [id] and starts the commit timer. False, and nothing happens, for the recording session.
   */
  suspend fun hide(id: Long): Boolean =
    lock.withLock {
      if (recordingSessionId.value == id) return false
      commitLocked()
      repository.hideSession(id)
      pendingId = id
      timer =
        scope.launch {
          delay(undoMillis)
          lock.withLock { if (pendingId == id) commitLocked() }
        }
      true
    }

  /** Cancels the commit of [id] and shows it again. Does nothing when it is not the pending one. */
  suspend fun undo(id: Long) {
    lock.withLock {
      if (pendingId != id) return
      timer?.cancel()
      timer = null
      pendingId = null
      repository.restoreSession(id)
    }
  }

  /** Deletes every hidden session now. */
  suspend fun commitPending() {
    lock.withLock {
      timer?.cancel()
      timer = null
      pendingId = null
      repository.pendingDeletes().forEach { repository.deleteSession(it) }
    }
  }

  private suspend fun commitLocked() {
    val id = pendingId ?: return
    timer?.cancel()
    timer = null
    pendingId = null
    repository.deleteSession(id)
  }
}
