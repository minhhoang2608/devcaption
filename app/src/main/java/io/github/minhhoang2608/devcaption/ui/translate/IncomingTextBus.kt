package io.github.minhhoang2608.devcaption.ui.translate

import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

/** Text handed to the Dịch screen from outside it (share, selection menu, floating window). */
data class IncomingText(
  val id: Long,
  val text: String,
  val autoTranslate: Boolean,
  val preset: TranslateResult? = null,
  /** A saved translation opened from Lịch sử: shown as it is, never translated again. */
  val saved: HistoryItem? = null,
)

/**
 * Process-wide hand-off. The pending item is held in a [StateFlow] so a cold start (no ViewModel
 * yet) and `onNewIntent` both work.
 */
class IncomingTextBus {
  private val _pending = MutableStateFlow<IncomingText?>(null)
  val pending: StateFlow<IncomingText?> = _pending

  // One stream per consumer: the ViewModel clears [pending] when it takes the text, which can
  // happen before the shell's collector runs (StateFlow conflation), so the shell gets its own
  // single-consumer signal. Buffered until collected, so a cold start still switches the tab.
  private val _switchToTranslate = Channel<Long>(Channel.CONFLATED)
  val switchToTranslate: Flow<Long> = _switchToTranslate.receiveAsFlow()

  private var nextId = 1L

  fun publish(text: String, autoTranslate: Boolean, preset: TranslateResult? = null) {
    synchronized(this) {
      val id = nextId++
      _pending.value = IncomingText(id, text, autoTranslate, preset)
      _switchToTranslate.trySend(id)
    }
  }

  fun publishSaved(item: HistoryItem) {
    synchronized(this) {
      _pending.value = IncomingText(nextId++, item.source, autoTranslate = false, saved = item)
    }
  }

  /** Clears the pending item only if it is still [id], so a newer item is never lost. */
  fun consume(id: Long) {
    _pending.update { if (it?.id == id) null else it }
  }

  companion object {
    const val EXTRA_INCOMING_TEXT = "io.github.minhhoang2608.devcaption.extra.INCOMING_TEXT"
    const val EXTRA_AUTO_TRANSLATE = "io.github.minhhoang2608.devcaption.extra.AUTO_TRANSLATE"
  }
}
