package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Turns speech events into the caption list: one trailing interim line that is replaced as text
 * grows, and one caption per final sentence. Finals show in English at once; the [CaptionQueue]
 * groups them into batches that [translator] translates, and the Vietnamese text is filled in by
 * caption id, so captions stay in speech order whatever order batches finish. Interim text is never
 * translated.
 *
 * [LiveContext] and [CaptionQueue] are not thread-safe: run everything on a scope with a
 * single-threaded dispatcher.
 */
class LiveSession(
  events: Flow<SpeechEvent>,
  private val translator: LiveTranslator,
  queue: CaptionQueue,
  private val scope: CoroutineScope,
  private val speakers: SpeakerDirectory = NoSpeakerDirectory,
  private val nowMs: () -> Long,
) {
  private val all = MutableStateFlow<List<Caption>>(emptyList())
  private val hiddenIds = mutableSetOf<Long>()
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())

  /** Captions to show: everything except finals of "Tôi" speakers. */
  val captions: StateFlow<List<Caption>> = _captions.asStateFlow()

  /** The full list, including hidden "Tôi" captions; this is what gets saved. */
  val allCaptions: StateFlow<List<Caption>> = all.asStateFlow()

  private val context = LiveContext()
  private val queueEvents = Channel<CaptionQueueEvent>(Channel.UNLIMITED)
  private val pending = ArrayDeque<Long>()
  private val translations = mutableListOf<Job>()
  private var nextId = 1L
  private var stopped = false

  /** Why the speech events ended abnormally (e.g. microphone failure); null otherwise. */
  var failure: Exception? = null
    private set

  private val meJob: Job =
    scope.launch {
      var known = emptySet<Int>()
      speakers.speakers.collect { map ->
        val now = map.filterValues { it.isMe }.keys
        val added = now - known
        known = now
        if (added.isNotEmpty()) {
          hiddenIds += all.value.filter { !it.isInterim && it.speakerIndex in added }.map { it.id }
          publish()
        }
      }
    }

  private val eventsJob: Job =
    scope.launch {
      try {
        events.collect(::onEvent)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        failure = e
      } finally {
        finish()
      }
    }

  private val batchJob: Job =
    scope.launch { queueEvents.receiveAsFlow().captionBatches(queue, nowMs).collect(::onBatch) }

  /** Stops listening and flushes the pending batch; running translations still finish. */
  fun stop() {
    eventsJob.cancel()
    finish()
  }

  private fun publish() {
    val hidden = hiddenIds
    _captions.value = all.value.filter { it.id !in hidden }
  }

  private fun updateAll(transform: (List<Caption>) -> List<Caption>) {
    all.update(transform)
    publish()
  }

  /** Completes when the last batch has been translated (after [stop] or the end of events). */
  suspend fun join() {
    batchJob.join()
    translations.toList().forEach { it.join() }
  }

  private fun finish() {
    if (stopped) return
    stopped = true
    meJob.cancel()
    queueEvents.trySend(CaptionQueueEvent.Stop(nowMs()))
    queueEvents.close()
  }

  private fun onEvent(event: SpeechEvent) {
    when (event) {
      is SpeechEvent.Interim -> onInterim(event.text, event.speakerIndex)
      is SpeechEvent.Final -> onFinal(event)
      is SpeechEvent.Failed -> Unit
    }
  }

  private fun onInterim(text: String, speaker: Int?) {
    val id = nextId
    var used = false
    val speakerIndex = speaker ?: 0
    val known = speaker != null
    updateAll { list ->
      val last = list.lastOrNull()
      if (last != null && last.isInterim) {
        list.dropLast(1) +
          last.copy(english = text, speakerIndex = speakerIndex, speakerKnown = known)
      } else {
        used = true
        list + Caption(id, speakerIndex, text, null, null, isInterim = true, speakerKnown = known)
      }
    }
    if (used) nextId++
    queueEvents.trySend(CaptionQueueEvent.Interim(nowMs()))
  }

  private fun onFinal(event: SpeechEvent.Final) {
    val text = event.text
    if (text.isBlank()) return
    val id = nextId++
    val mine = speakers.isMe(event.speakerIndex)
    if (mine) hiddenIds += id
    updateAll { list ->
      list.filterNot { it.isInterim } +
        Caption(id, event.speakerIndex, text, null, null, isInterim = false)
    }
    // "Tôi" finals stay English and never reach the translator (saves the free-tier budget).
    if (mine) return
    pending.addLast(id)
    queueEvents.trySend(CaptionQueueEvent.Final(nowMs(), event.speakerIndex, text))
  }

  private fun onBatch(batch: CaptionBatch) {
    // Batches leave the queue in speech order, so they own the oldest pending ids.
    val ids = List(minOf(batch.sentences.size, pending.size)) { pending.removeFirst() }
    translations.removeAll { it.isCompleted }
    translations +=
      scope.launch {
        val result =
          try {
            translator.translate(batch, context)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            null
          }
        if (result != null) fill(ids, result)
      }
  }

  private fun fill(ids: List<Long>, result: LiveTranslation) {
    val source = result.source.toCaptionSource()
    updateAll { list ->
      list.map { caption ->
        val i = ids.indexOf(caption.id)
        if (i < 0) caption
        else caption.copy(vietnamese = result.sentences.getOrNull(i)?.vietnamese, source = source)
      }
    }
  }
}

private fun LiveSource.toCaptionSource(): CaptionSource =
  when (this) {
    LiveSource.Online -> CaptionSource.Online
    LiveSource.Offline -> CaptionSource.Offline
  }
