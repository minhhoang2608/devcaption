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
  /** True when the queue took a rate-limit slot for this [CaptionEngine.Llm] batch. */
  val slotTaken: Boolean = engine == CaptionEngine.Llm,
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
  /** Maps the queue's monotonic time to the time base the [rateLimiter] is used with. */
  private val instantOf: (Long) -> Instant = Instant::ofEpochMilli,
  /**
   * When set, a final goes out at once (one card, one call) while more than this many slots are
   * left; at or below it, finals group like a normal batch so the last slots stretch further.
   */
  private val instantWhileAbove: Int? = null,
  /**
   * Read at each final and flush. True when the first model is paid and the per-minute limit is
   * off: no slot is taken and every final goes out at once.
   */
  private val skipSlot: () -> Boolean = { false },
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
        if (
          sentences.size >= maxSentences ||
            skipSlot() ||
            (instantWhileAbove != null && !isLow(event.atMs))
        ) {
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

  /** True when grouping is on and no more than the reserve of slots is left at [nowMs]. */
  fun isLow(nowMs: Long): Boolean {
    val reserve = instantWhileAbove ?: return false
    return remaining(nowMs) <= reserve
  }

  /** Slots left at [nowMs]. */
  fun remaining(nowMs: Long): Int = rateLimiter.remaining(instantOf(nowMs))

  /** Slots a caller must leave for new sends (0 when grouping is off). */
  val reserve: Int
    get() = instantWhileAbove ?: 0

  /** When the oldest slot frees up, in queue time, or null when the whole capacity is free. */
  fun nextRefillAtMs(nowMs: Long): Long? {
    val now = instantOf(nowMs).toEpochMilli()
    return rateLimiter.nextRefillAt(instantOf(nowMs))?.let { nowMs + (it.toEpochMilli() - now) }
  }

  private fun flush(reason: CaptionFlushReason, atMs: Long): CaptionBatch? {
    if (sentences.isEmpty()) return null
    val skip = skipSlot()
    val engine =
      if (skip || rateLimiter.tryAcquire(instantOf(atMs))) CaptionEngine.Llm
      else CaptionEngine.Offline
    val batch =
      CaptionBatch(
        atMs,
        reason,
        speaker,
        sentences.toList(),
        engine,
        slotTaken = !skip && engine == CaptionEngine.Llm,
      )
    sentences.clear()
    return batch
  }
}

/**
 * Maps a monotonic time ([monoStartMs] and later) onto the wall clock that began at [wallStartMs],
 * so a queue shares one time base with text translations on the same limiter.
 */
fun wallClockOf(wallStartMs: Long, monoStartMs: Long): (Long) -> Instant = { ms ->
  Instant.ofEpochMilli(wallStartMs + (ms - monoStartMs))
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
