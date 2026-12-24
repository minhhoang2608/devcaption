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
 * grows, and one card per sentence. Engine finals are cut on short pauses, not on sentence ends, so
 * they are joined into cards first: the newest card of a speaker takes more finals until its
 * sentence ends, another speaker talks or it reaches [MAX_CARD_CHARS]. A card is sent for
 * translation as soon as its sentence ends, the speaker pauses (`UtteranceEnd`), [maxOpenMs] pass
 * while it grows, or the session stops; until its first send it is shown at the start of the
 * interim line. When words join a card after it was sent, it is sent again and the newest
 * translation wins. A card has at most one request at a time: changes made while its request runs
 * wait, and its newest text is sent once when that reply (or failure) arrives, also after a stop.
 * The [CaptionQueue] decides LLM or offline per request, and the Vietnamese text is filled in by
 * caption id, so captions stay in speech order whatever order replies arrive. Interim text never
 * goes to the [translator].
 *
 * Each send also asks [drafts] for an instant on-device translation, shown as a draft until the
 * real translation (streamed or whole) replaces it. A draft never replaces a real translation, and
 * a draft of older text never replaces a newer one. The interim line gets a draft too, at most one
 * request at a time and [INTERIM_DRAFT_GAP_MS] apart, always for its newest text; the previous
 * draft stays until the next one arrives and goes when the line does.
 *
 * Caption ids start at [firstId], so a run that continues a session never reuses an id.
 *
 * Every reply that fills a card is timed with [nowMs] and reported to [latencyLog].
 *
 * [LiveContext] and [CaptionQueue] are not thread-safe: run everything on a scope with a
 * single-threaded dispatcher.
 */
class LiveSession(
  events: Flow<SpeechEvent>,
  private val translator: LiveTranslator,
  private val queue: CaptionQueue,
  private val scope: CoroutineScope,
  private val speakers: SpeakerDirectory = NoSpeakerDirectory,
  private val maxOpenMs: Long = 4_000,
  firstId: Long = 1,
  private val latencyLog: LatencyLog = NoLatencyLog,
  private val drafts: DraftTranslator = NoDraftTranslator,
  firstConnection: Int = 0,
  private val nowMs: () -> Long,
) {
  private val all = MutableStateFlow<List<Caption>>(emptyList())
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())
  private val _items = MutableStateFlow<List<LiveCaptionItem>>(emptyList())

  // A "Đây là tôi" mark belongs to one connection: a new connection may number speakers anew.
  private var connection = firstConnection

  /** The connection number the next run of the same controller must start after. */
  val nextConnection: Int
    get() = connection + 1

  private val connectionOf = HashMap<Long, Int>()
  private val marks = mutableSetOf<Pair<Int, Int>>()
  // Directory flags this session clears itself at a new connection; meJob must not unmark for them.
  private val clearing = mutableSetOf<Int>()

  /** Captions to show: everything except finals of marked "Tôi" speakers. */
  val captions: StateFlow<List<Caption>> = _captions.asStateFlow()

  /** The rows of the live list: cards, and one placeholder per run of hidden captions. */
  val items: StateFlow<List<LiveCaptionItem>> = _items.asStateFlow()

  /** The full list, including hidden "Tôi" captions; this is what gets saved. */
  val allCaptions: StateFlow<List<Caption>> = all.asStateFlow()

  private val context = LiveContext()
  private val queueEvents = Channel<CaptionQueueEvent>(Channel.UNLIMITED)
  private val pending = ArrayDeque<Pair<Long, Int>>()
  private val translations = mutableListOf<Job>()
  private var nextId = firstId
  private var stopped = false

  // The newest card, still taking words, and the engine's current interim text after it.
  private var card: OpenCard? = null
  private var interimText: String? = null
  private var interimSpeaker: Int? = null
  // The draft of the interim line, the text it was asked for, and the job asking for drafts.
  private var interimVi: String? = null
  private var interimDraftFor: String? = null
  private var interimDraftJob: Job? = null
  private val sentVersions = HashMap<Long, Int>()
  // Cards with a request queued or running, and those of them that changed meanwhile.
  private val inFlight = HashSet<Long>()
  private val held = HashSet<Long>()
  private var queueClosed = false

  // Cards the per-minute limit sent offline: shown with the ML Kit text, retried while fresh.
  private val retry = HashSet<Long>()
  private var retryJob: Job? = null
  private val filledVersions = HashMap<Long, Int>()
  private val draftVersions = HashMap<Long, Int>()

  // Timing for the latency log: when each card showed and each version was sent.
  private val shownAtMs = HashMap<Long, Long>()
  private val sentAtMs = HashMap<Pair<Long, Int>, Long>()
  private val firstFilled = HashSet<Long>()
  private val firstTextAtMs = HashMap<Pair<Long, Int>, Long>()
  private val recentSends = ArrayDeque<Long>()
  private var inflight = 0

  /** Why the speech events ended abnormally (e.g. microphone failure); null otherwise. */
  var failure: Exception? = null
    private set

  private val meJob: Job =
    scope.launch {
      var known = emptySet<Int>()
      speakers.speakers.collect { map ->
        val now = map.filterValues { it.isMe }.keys
        val added = now - known
        val removed = known - now
        known = now
        for (index in removed) {
          if (!clearing.remove(index)) showHidden(connection, index)
        }
        if (added.isNotEmpty()) {
          for (index in added) marks += connection to index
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

  /**
   * Stops listening and flushes the pending batch; running translations still finish. Also ends the
   * "me" collector: only this call (or cancelling the scope) does, so marking still works after the
   * speech flow ended by itself. Call it on the session's scope thread, like [showHidden].
   */
  fun stop() {
    eventsJob.cancel()
    meJob.cancel() // the "me" collector outlives a natural end of the event flow; stop() ends it
    finish()
  }

  private fun connectionOf(caption: Caption): Int = connectionOf[caption.id] ?: connection

  private fun isMarked(connection: Int, speaker: Int) = (connection to speaker) in marks

  /** A final is hidden by the mark of its own connection; the interim line by the current one. */
  private fun isHidden(caption: Caption): Boolean =
    if (caption.isInterim) caption.speakerKnown && isMarked(connection, caption.speakerIndex)
    else isMarked(connectionOf(caption), caption.speakerIndex)

  private fun publish() {
    val list = all.value
    _captions.value = list.filterNot(::isHidden)
    _items.value = captionItems(list, ::connectionOf, ::isHidden)
  }

  /**
   * Removes the mark of [speakerIndex] on [connection] and shows its captions again, in their
   * original place. Those that were never translated are translated now; the English shows until
   * the reply arrives. After the session's queue is closed they stay English. Call it on the
   * session's scope thread.
   */
  fun showHidden(connection: Int, speakerIndex: Int) {
    if (!marks.remove(connection to speakerIndex)) return
    publish()
    if (queueClosed) return
    var queued = false
    for (caption in all.value) {
      if (caption.isInterim || caption.speakerIndex != speakerIndex) continue
      if (connectionOf(caption) != connection) continue
      if (caption.vietnamese != null || caption.id in inFlight) continue
      enqueue(caption.id, speakerIndex, caption.english)
      queued = true
    }
    if (!queued) return
    // Flush now: a pause or a window end may be far away.
    queueEvents.trySend(
      if (stopped) CaptionQueueEvent.Stop(nowMs(), last = false)
      else CaptionQueueEvent.UtteranceEnd(nowMs())
    )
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

  /**
   * Flushes the interim tail and the open card when the speech flow ends or [stop] is called. It
   * does not end the "me" collector; marks stay live until [stop] or the scope is cancelled.
   */
  private fun finish() {
    if (stopped) return
    stopped = true
    // The last words were still interim: keep and translate them as a final.
    val tail = interimText?.trim().orEmpty()
    if (tail.isNotEmpty()) {
      val speaker = interimSpeaker ?: card?.speaker ?: 0
      if (card?.speaker != speaker) closeCard()
      addPiece(SentencePiece(tail, ended = false), speaker)
    }
    interimText = null
    closeCard()
    renderTrailing()
    interimDraftJob?.cancel()
    if (inFlight.isEmpty()) closeQueue()
    else queueEvents.trySend(CaptionQueueEvent.Stop(nowMs(), last = false))
  }

  private fun closeQueue() {
    if (queueClosed) return
    queueClosed = true
    retry.clear()
    retryJob?.cancel()
    queueEvents.trySend(CaptionQueueEvent.Stop(nowMs()))
    queueEvents.close()
  }

  private fun onEvent(event: SpeechEvent) {
    when (event) {
      is SpeechEvent.Interim -> onInterim(event.text, event.speakerIndex)
      is SpeechEvent.Final -> onFinal(event)
      SpeechEvent.UtteranceEnd -> onUtteranceEnd()
      SpeechEvent.NewConnection -> onNewConnection()
      is SpeechEvent.Failed -> Unit
    }
  }

  /**
   * The speech engine reconnected or switched: the open card and the interim line belong to the old
   * connection. Speaker numbers may mean other people now, so the marks of this connection end here
   * (their captions stay hidden behind their placeholders).
   */
  private fun onNewConnection() {
    closeCard()
    interimText = null
    interimSpeaker = null
    renderTrailing()
    for ((conn, index) in marks.toList()) {
      if (conn != connection) continue
      if (speakers.isMe(index)) {
        clearing += index
        speakers.setMe(index, false)
      }
    }
    connection++
    publish()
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
    if (card?.speaker != event.speakerIndex) closeCard()
    for (piece in SentenceSplitter.split(event.text)) addPiece(piece, event.speakerIndex)
    renderTrailing()
  }

  /**
   * The speaker paused: translate the newest card now instead of waiting. The card stays open, so
   * words that finish its sentence after the pause join it and it is translated again.
   */
  private fun onUtteranceEnd() {
    sendCard()
    renderTrailing()
    queueEvents.trySend(CaptionQueueEvent.UtteranceEnd(nowMs()))
  }

  /** Adds [piece] to the open card of [speaker], or starts one, and sends it when it ends. */
  private fun addPiece(piece: SentencePiece, speaker: Int) {
    val open = card
    if (open == null) {
      card = OpenCard(speaker, piece.text)
    } else {
      val glue = if (piece.text.first() in ".,;:?!…") "" else " "
      open.text = open.text + glue + piece.text
      open.id?.let { id ->
        val text = open.text
        updateAll { list -> list.map { if (it.id == id) it.copy(english = text) else it } }
      }
    }
    val current = card ?: return
    current.dirty = true
    if (piece.ended || current.text.length >= MAX_CARD_CHARS) {
      closeCard()
    } else if (current.timer == null) {
      current.timer =
        scope.launch {
          delay(maxOpenMs)
          current.timer = null
          if (card === current) {
            sendCard()
            renderTrailing()
          }
        }
    }
  }

  /** Sends the open card if it changed since it was last sent, then lets it take no more words. */
  private fun closeCard() {
    sendCard()
    card?.timer?.cancel()
    card = null
  }

  /**
   * Shows the open card as a caption (the first time) and queues its current text for translation.
   * The card stays open; a later send of the same card replaces its translation.
   */
  private fun sendCard() {
    val open = card ?: return
    open.timer?.cancel()
    open.timer = null
    if (!open.dirty) return
    open.dirty = false
    val text = open.text
    val speaker = open.speaker
    val mine = isMarked(connection, speaker)
    val shown = open.id
    val id = shown ?: showCard(open)
    // "Tôi" finals stay English and never reach the translator (saves the free-tier budget).
    if (mine) return
    // One request per card: the newest text goes once the running request answers.
    if (id in inFlight) {
      held += id
      return
    }
    enqueue(id, speaker, text)
  }

  /** Queues [text] as the next version of card [id]. */
  private fun enqueue(id: Long, speaker: Int, text: String) {
    inFlight += id
    val version = (sentVersions[id] ?: 0) + 1
    sentVersions[id] = version
    pending.addLast(id to version)
    val now = nowMs()
    sentAtMs[id to version] = now
    recentSends.addLast(now)
    queueEvents.trySend(CaptionQueueEvent.Final(nowMs(), speaker, text))
    requestDraft(id, version, text)
  }

  /** Asks for an instant draft of version [version] of card [id]; see [showDraft]. */
  private fun requestDraft(id: Long, version: Int, text: String) {
    if (drafts === NoDraftTranslator) return
    scope.launch {
      val vi = drafts.draft(text) ?: return@launch
      showDraft(id, version, vi)
    }
  }

  /**
   * Shows [vi] as the draft of card [id] while the card has no real translation of this text or a
   * newer one, and no newer draft.
   */
  private fun showDraft(id: Long, version: Int, vi: String) {
    if (version <= (filledVersions[id] ?: 0) || version <= (draftVersions[id] ?: 0)) return
    draftVersions[id] = version
    updateAll { list ->
      list.map { c ->
        if (c.id == id && (c.vietnamese == null || c.draft)) c.copy(vietnamese = vi, draft = true)
        else c
      }
    }
  }

  /** Adds [open] to the caption list, before the interim line, and returns its new id. */
  private fun showCard(open: OpenCard): Long {
    val id = nextId++
    open.id = id
    connectionOf[id] = connection
    shownAtMs[id] = nowMs()
    val mine = isMarked(connection, open.speaker)
    // The interim line's draft stays on the card until the card's own draft or translation arrives,
    // so the Vietnamese does not blink out when the words become a card.
    val vi = if (mine) null else interimVi
    val caption =
      Caption(id, open.speaker, open.text, vi, null, isInterim = false, draft = vi != null)
    updateAll { list ->
      val last = list.lastOrNull()
      if (last != null && last.isInterim) list.dropLast(1) + caption + last else list + caption
    }
    return id
  }

  /** Shows the unsent open card and the interim text as the one trailing interim line. */
  private fun renderTrailing() {
    val unsent = card?.takeIf { it.id == null }
    val text = trailingText()
    if (text.isBlank()) {
      interimVi = null
      interimDraftFor = null
    }
    val vi = interimVi
    val speakerIndex = unsent?.speaker ?: interimSpeaker ?: 0
    val known = unsent != null || interimSpeaker != null
    var used = false
    val id = nextId
    updateAll { list ->
      val last = list.lastOrNull()
      val rest = if (last != null && last.isInterim) list.dropLast(1) else list
      when {
        text.isBlank() -> rest
        last != null && last.isInterim ->
          rest +
            last.copy(
              english = text,
              vietnamese = vi,
              speakerIndex = speakerIndex,
              speakerKnown = known,
              draft = vi != null,
            )
        else -> {
          used = true
          rest +
            Caption(
              id,
              speakerIndex,
              text,
              vi,
              null,
              isInterim = true,
              speakerKnown = known,
              draft = vi != null,
            )
        }
      }
    }
    if (used) nextId++
    requestInterimDraft()
  }

  /** "Tôi" speech stays English, so the interim line of "Tôi" needs no draft. */
  private fun trailingIsMine(): Boolean =
    (card?.takeIf { it.id == null }?.speaker ?: interimSpeaker)?.let { isMarked(connection, it) } ==
      true

  /** The unsent open card and the interim text, as the trailing interim line shows them. */
  private fun trailingText(): String =
    listOfNotNull(card?.takeIf { it.id == null }?.text, interimText).joinToString(" ")

  /**
   * Keeps one job asking for drafts of the interim line: after each answer it waits
   * [INTERIM_DRAFT_GAP_MS] and asks again only if the line changed, so fast interim text never
   * piles up on-device work. An answer for a line that has gone in the meantime is dropped.
   */
  private fun requestInterimDraft() {
    if (drafts === NoDraftTranslator || stopped || interimDraftJob?.isActive == true) return
    interimDraftJob =
      scope.launch {
        while (true) {
          val text = trailingText()
          if (text.isBlank() || text == interimDraftFor || trailingIsMine()) break
          interimDraftFor = text
          val vi = drafts.draft(text)
          if (vi != null && interimDraftFor == text) {
            interimVi = vi
            renderTrailing()
          }
          delay(INTERIM_DRAFT_GAP_MS)
        }
      }
  }

  private fun onBatch(batch: CaptionBatch) {
    // Batches leave the queue in speech order, so they own the oldest pending sends.
    val sends = List(minOf(batch.sentences.size, pending.size)) { pending.removeFirst() }
    translations.removeAll { it.isCompleted }
    inflight++
    translations +=
      scope.launch {
        val result =
          try {
            translator.translate(batch, context) { partial -> showPartial(sends, partial) }
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            null
          } finally {
            inflight--
          }
        if (result != null) fill(sends, result)
        sends.forEach {
          sentAtMs.remove(it)
          firstTextAtMs.remove(it)
        }
        release(sends)
      }
  }

  /**
   * Shows the Vietnamese text of a reply that is still streaming in. A card that already has a
   * translation keeps it until the new text is at least as long, so it never shrinks while the
   * reply arrives. The final reply replaces it in [fill].
   */
  private fun showPartial(sends: List<Pair<Long, Int>>, partial: List<String?>) {
    val updates = HashMap<Long, String>()
    val now = nowMs()
    sends.forEachIndexed { i, send ->
      val (id, version) = send
      val text = partial.getOrNull(i)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
      if (version <= (filledVersions[id] ?: 0)) return@forEachIndexed
      firstTextAtMs.putIfAbsent(send, now)
      updates[id] = text
    }
    if (updates.isEmpty()) return
    updateAll { list ->
      list.map { c ->
        val text = updates[c.id]
        if (text != null && text.length >= (c.vietnamese?.length ?: 0)) {
          c.copy(vietnamese = text, draft = false)
        } else c
      }
    }
  }

  /** The request of each card in [sends] is over: send cards that changed meanwhile once more. */
  private fun release(sends: List<Pair<Long, Int>>) {
    var resent = false
    for ((id, _) in sends) {
      inFlight -= id
      if (!held.remove(id)) continue
      val caption = all.value.firstOrNull { it.id == id } ?: continue
      if (isMarked(connectionOf(caption), caption.speakerIndex)) continue
      enqueue(id, caption.speakerIndex, caption.english)
      resent = true
    }
    if (!stopped) return
    // After a stop no window or pause flushes the queue, so flush the resends now.
    if (resent) queueEvents.trySend(CaptionQueueEvent.Stop(nowMs(), last = false))
    if (inFlight.isEmpty()) closeQueue()
  }

  private fun fill(sends: List<Pair<Long, Int>>, result: LiveTranslation) {
    val source = result.source.toCaptionSource()
    val reason = result.warning.takeIf { source == CaptionSource.Offline }
    val updates = HashMap<Long, String?>()
    val waits = HashMap<Long, Long>()
    val now = nowMs()
    while (recentSends.isNotEmpty() && recentSends.first() <= now - 60_000) {
      recentSends.removeFirst()
    }
    sends.forEachIndexed { i, (id, version) ->
      // A reply for an older text of a card never replaces a newer translation.
      if (version > (filledVersions[id] ?: 0)) {
        filledVersions[id] = version
        updates[id] = result.sentences.getOrNull(i)?.vietnamese
        val wait = now - (sentAtMs[id to version] ?: now)
        waits[id] = wait
        val first = if (firstFilled.add(id)) now - (shownAtMs[id] ?: now) else null
        latencyLog.reply(
          LatencyEntry(
            cardId = id,
            send = version,
            waitMs = wait,
            firstTextMs =
              firstTextAtMs[id to version]?.let { it - (sentAtMs[id to version] ?: it) },
            firstMs = first,
            source = source,
            model = result.model,
            reason = reason,
            inflight = inflight,
            sendsLastMin = recentSends.size,
            promptTokens = result.promptTokens,
            reasoningTokens = result.reasoningTokens,
          )
        )
      }
    }
    for (id in updates.keys) {
      if (reason == LiveWarning.PerMinuteLimit) retry += id else retry -= id
    }
    scheduleRetry()
    if (updates.isEmpty()) return
    updateAll { list ->
      list.map { caption ->
        val vi = updates[caption.id]
        if (caption.id !in updates) caption
        // A reply with no text for this card keeps its draft rather than showing nothing.
        else if (vi == null && caption.draft) caption
        else
          caption.copy(
            vietnamese = vi,
            source = source,
            offlineReason = reason,
            latencyMs = waits[caption.id],
            draft = false,
          )
      }
    }
  }

  /**
   * One timer re-sends cards the per-minute limit sent offline, newest first, once a slot is free
   * beyond the reserve kept for new cards. Cards older than [RETRY_MAX_AGE_MS] stay offline.
   */
  private fun scheduleRetry() {
    if (retry.isEmpty() || queueClosed || retryJob?.isActive == true) return
    retryJob =
      scope.launch {
        while (retry.isNotEmpty() && !queueClosed) {
          val now = nowMs()
          retry.removeAll { id ->
            now - (shownAtMs[id] ?: now) > RETRY_MAX_AGE_MS || id in inFlight
          }
          if (retry.isEmpty()) break
          if (queue.remaining(now) > queue.reserve) {
            val id = retry.max()
            retry -= id
            val caption = all.value.firstOrNull { it.id == id }
            if (caption != null && !isMarked(connectionOf(caption), caption.speakerIndex)) {
              enqueue(id, caption.speakerIndex, caption.english)
              if (stopped) queueEvents.trySend(CaptionQueueEvent.Stop(nowMs(), last = false))
            }
            continue
          }
          val refill = queue.nextRefillAtMs(now)
          delay(((refill ?: (now + RETRY_POLL_MS)) - now).coerceAtLeast(RETRY_POLL_MS))
        }
      }
  }

  /** The newest card of [speaker]: it takes more words until its sentence ends. */
  private class OpenCard(val speaker: Int, var text: String) {
    /** Caption id once the card has been shown as a caption; null while it is still interim. */
    var id: Long? = null
    /** True when the text changed since it was last sent for translation. */
    var dirty = false
    var timer: Job? = null
  }

  private companion object {
    /** A card this long takes no more words, so one translation request stays small. */
    const val MAX_CARD_CHARS = 300

    /** The least time between two drafts of the interim line. */
    const val INTERIM_DRAFT_GAP_MS = 300L

    /** A card the limit sent offline is retried only while it is this young. */
    const val RETRY_MAX_AGE_MS = 30_000L

    /** The least wait between two looks at the rate limiter by the retry timer. */
    const val RETRY_POLL_MS = 250L
  }
}

private fun LiveSource.toCaptionSource(): CaptionSource =
  when (this) {
    LiveSource.Online -> CaptionSource.Online
    LiveSource.Offline -> CaptionSource.Offline
  }
