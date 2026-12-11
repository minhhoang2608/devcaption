package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Turns speech events into the caption list: one trailing interim line that is replaced as text
 * grows, and one caption per final sentence. Engine finals are cut on short pauses, not on sentence
 * ends, so they are joined into sentences first: a final that does not end a sentence stays open
 * and is shown at the start of the interim line until its sentence ends, another speaker's final
 * arrives, [maxOpenMs] pass or the session stops. Sentences show in English at once; the
 * [CaptionQueue] groups them into batches that [translator] translates, and the Vietnamese text is
 * filled in by caption id, so captions stay in speech order whatever order batches finish. Interim
 * text is never translated.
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
  private val maxOpenMs: Long = 4_000,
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

  // The sentence being assembled from finals, and the engine's current interim text after it.
  private var openText: String? = null
  private var openSpeaker = 0
  private var openJob: Job? = null
  private var interimText: String? = null
  private var interimSpeaker: Int? = null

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
    // The last words were still interim: keep and translate them as a final.
    val tail = interimText?.trim().orEmpty()
    if (tail.isNotEmpty()) {
      val speaker = interimSpeaker ?: openSpeaker
      if (openText != null && speaker != openSpeaker) closeOpen()
      addPiece(SentencePiece(tail, ended = false), speaker)
    }
    interimText = null
    closeOpen()
    renderTrailing()
    meJob.cancel()
    queueEvents.trySend(CaptionQueueEvent.Stop(nowMs()))
    queueEvents.close()
  }

  private fun onEvent(event: SpeechEvent) {
    when (event) {
      is SpeechEvent.Interim -> onInterim(event.text, event.speakerIndex)
      is SpeechEvent.Final -> onFinal(event)
      SpeechEvent.UtteranceEnd -> onUtteranceEnd()
      is SpeechEvent.Failed -> Unit
    }
  }

  private fun onInterim(text: String, speaker: Int?) {
    interimText = text
    interimSpeaker = speaker
    renderTrailing()
    queueEvents.trySend(CaptionQueueEvent.Interim(nowMs()))
  }

  private fun onFinal(event: SpeechEvent.Final) {
    if (event.text.isBlank()) return
    // The interim line showed these words; the final replaces it.
    interimText = null
    interimSpeaker = null
    if (openText != null && openSpeaker != event.speakerIndex) closeOpen()
    for (piece in SentenceSplitter.split(event.text)) addPiece(piece, event.speakerIndex)
    renderTrailing()
  }

  /**
   * The speaker paused: close the open sentence and flush the batch now instead of waiting for the
   * queue window, so the Vietnamese follows the English without the extra wait.
   */
  private fun onUtteranceEnd() {
    closeOpen()
    renderTrailing()
    queueEvents.trySend(CaptionQueueEvent.UtteranceEnd(nowMs()))
  }

  /** Adds [piece] to the open sentence of [speaker] and closes it when the piece ends it. */
  private fun addPiece(piece: SentencePiece, speaker: Int) {
    val open = openText
    if (open == null) {
      openText = piece.text
      openSpeaker = speaker
      openJob =
        scope.launch {
          delay(maxOpenMs)
          openJob = null
          closeOpen()
          renderTrailing()
        }
    } else {
      val glue = if (piece.text.first() in ".,;:?!…") "" else " "
      openText = open + glue + piece.text
    }
    if (piece.ended) closeOpen()
  }

  /** Turns the open sentence into a final caption and queues it for translation. */
  private fun closeOpen() {
    val text = openText ?: return
    openText = null
    openJob?.cancel()
    openJob = null
    val speaker = openSpeaker
    val id = nextId++
    val mine = speakers.isMe(speaker)
    if (mine) hiddenIds += id
    updateAll { list ->
      val caption = Caption(id, speaker, text, null, null, isInterim = false)
      val last = list.lastOrNull()
      if (last != null && last.isInterim) list.dropLast(1) + caption + last else list + caption
    }
    // "Tôi" finals stay English and never reach the translator (saves the free-tier budget).
    if (mine) return
    pending.addLast(id)
    queueEvents.trySend(CaptionQueueEvent.Final(nowMs(), speaker, text))
  }

  /** Shows the open sentence and the interim text as the one trailing interim line. */
  private fun renderTrailing() {
    val text = listOfNotNull(openText, interimText).joinToString(" ")
    val speakerIndex = if (openText != null) openSpeaker else interimSpeaker ?: 0
    val known = openText != null || interimSpeaker != null
    var used = false
    val id = nextId
    updateAll { list ->
      val last = list.lastOrNull()
      val rest = if (last != null && last.isInterim) list.dropLast(1) else list
      when {
        text.isBlank() -> rest
        last != null && last.isInterim ->
          rest + last.copy(english = text, speakerIndex = speakerIndex, speakerKnown = known)
        else -> {
          used = true
          rest + Caption(id, speakerIndex, text, null, null, isInterim = true, speakerKnown = known)
        }
      }
    }
    if (used) nextId++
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
