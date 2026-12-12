package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Input of the [CaptionQueue]; [atMs] is a monotonic clock in milliseconds. */
sealed interface CaptionQueueEvent {
  val atMs: Long

  data class Final(override val atMs: Long, val speaker: Int, val text: String) : CaptionQueueEvent

  data class Interim(override val atMs: Long) : CaptionQueueEvent

  data class UtteranceEnd(override val atMs: Long) : CaptionQueueEvent

  /**
   * Flushes the open batch. With [last] the queue closes; without it the session has stopped but
   * still waits for replies that may send a card's newest text once more.
   */
  data class Stop(override val atMs: Long, val last: Boolean = true) : CaptionQueueEvent
}

enum class CaptionFlushReason(val code: String) {
  Window("window"),
  Size("size"),
  Speaker("speaker"),
  UtteranceEnd("utterance_end"),
  Stop("stop"),
}

enum class CaptionEngine(val code: String) {
  Llm("llm"),
  Offline("offline"),
}

/** One batch of sentences of a single speaker, sent to the LLM or to the offline translator. */
data class CaptionBatch(
  val flushAtMs: Long,
  val reason: CaptionFlushReason,
  val speaker: Int,
  val sentences: List<String>,
  val engine: CaptionEngine,
)

/**
 * Groups final sentences into batches (3 s window from the first sentence, at most [maxSentences],
 * one speaker per batch) and decides per batch between the LLM (when the [rateLimiter] allows) and
 * the offline translator. Not thread-safe; see [captionBatches].
 */
class CaptionQueue(
  private val rateLimiter: RateLimiter,
  private val windowMs: Long = 3_000,
  private val maxSentences: Int = 3,
) {
  private val sentences = mutableListOf<String>()
  private var speaker = 0
  private var openedAtMs = 0L
  private var closed = false

  fun onEvent(event: CaptionQueueEvent): List<CaptionBatch> {
    if (closed) return emptyList()
    val out = advanceTo(event.atMs).toMutableList()
    when (event) {
      is CaptionQueueEvent.Final -> {
        if (sentences.isNotEmpty() && speaker != event.speaker) {
          flush(CaptionFlushReason.Speaker, event.atMs)?.let(out::add)
        }
        if (sentences.isEmpty()) {
          speaker = event.speaker
          openedAtMs = event.atMs
        }
        sentences += event.text
        if (sentences.size >= maxSentences) {
          flush(CaptionFlushReason.Size, event.atMs)?.let(out::add)
        }
      }
      is CaptionQueueEvent.Interim -> Unit
      is CaptionQueueEvent.UtteranceEnd ->
        flush(CaptionFlushReason.UtteranceEnd, event.atMs)?.let(out::add)
      is CaptionQueueEvent.Stop -> {
        flush(CaptionFlushReason.Stop, event.atMs)?.let(out::add)
        if (event.last) closed = true
      }
    }
    return out
  }

  /** Flushes the open batch when its window has expired at [nowMs]. */
  fun advanceTo(nowMs: Long): List<CaptionBatch> {
    if (closed || sentences.isEmpty() || openedAtMs + windowMs > nowMs) return emptyList()
    return listOfNotNull(flush(CaptionFlushReason.Window, openedAtMs + windowMs))
  }

  /** When the open batch expires, or null when nothing is waiting. */
  fun nextDeadlineMs(): Long? = if (closed || sentences.isEmpty()) null else openedAtMs + windowMs

  private fun flush(reason: CaptionFlushReason, atMs: Long): CaptionBatch? {
    if (sentences.isEmpty()) return null
    val engine =
      if (rateLimiter.tryAcquire(Instant.ofEpochMilli(atMs))) CaptionEngine.Llm
      else CaptionEngine.Offline
    val batch = CaptionBatch(atMs, reason, speaker, sentences.toList(), engine)
    sentences.clear()
    return batch
  }
}

/**
 * Runs [queue] over this event flow and also fires the window while no new events arrive. [nowMs]
 * must use the same clock as the events' `atMs`.
 */
fun Flow<CaptionQueueEvent>.captionBatches(
  queue: CaptionQueue,
  nowMs: () -> Long,
): Flow<CaptionBatch> {
  val source = this
  return channelFlow {
    val mutex = Mutex()
    var timer: kotlinx.coroutines.Job? = null
    source.collect { event ->
      timer?.cancel()
      val out = mutex.withLock { queue.onEvent(event) }
      out.forEach { send(it) }
      timer = launch {
        while (true) {
          val deadline = mutex.withLock { queue.nextDeadlineMs() } ?: break
          delay(deadline - nowMs())
          withContext(NonCancellable) {
            val expired = mutex.withLock { queue.advanceTo(deadline) }
            expired.forEach { send(it) }
          }
        }
      }
    }
    timer?.cancel()
  }
}
