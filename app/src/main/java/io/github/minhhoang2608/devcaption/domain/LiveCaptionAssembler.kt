package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Turns speech events into the caption list: one trailing interim line that is replaced as text
 * grows, and one caption per final sentence that is translated on its own. Interim text is never
 * translated. Captions stay in the order the speech arrived, whatever order translations finish.
 */
class LiveSession(
  events: Flow<SpeechEvent>,
  private val engine: TranslateEngine,
  private val scope: CoroutineScope,
  private val direction: Direction = Direction.EN_VI,
) {
  private val _captions = MutableStateFlow<List<Caption>>(emptyList())
  val captions: StateFlow<List<Caption>> = _captions.asStateFlow()

  private var nextId = 1L

  init {
    scope.launch { events.collect(::onEvent) }
  }

  private fun onEvent(event: SpeechEvent) {
    when (event) {
      is SpeechEvent.Interim -> onInterim(event.text)
      is SpeechEvent.Final -> onFinal(event)
      is SpeechEvent.Failed -> Unit
    }
  }

  private fun onInterim(text: String) {
    val id = nextId
    var used = false
    _captions.update { list ->
      val last = list.lastOrNull()
      if (last != null && last.isInterim) {
        list.dropLast(1) + last.copy(english = text)
      } else {
        used = true
        list + Caption(id, 0, text, null, null, isInterim = true)
      }
    }
    if (used) nextId++
  }

  private fun onFinal(event: SpeechEvent.Final) {
    val text = event.text
    if (text.isBlank()) return
    val id = nextId++
    _captions.update { list ->
      list.filterNot { it.isInterim } +
        Caption(id, event.speakerIndex, text, null, null, isInterim = false)
    }
    scope.launch {
      val result =
        try {
          engine.translate(text, direction)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          null
        }
      if (result != null) {
        _captions.update { list ->
          list.map {
            if (it.id == id)
              it.copy(vietnamese = result.text, source = result.source.toCaptionSource())
            else it
          }
        }
      }
    }
  }
}

private fun TranslationSource.toCaptionSource(): CaptionSource =
  when (this) {
    TranslationSource.OPENROUTER -> CaptionSource.Online
    TranslationSource.MLKIT -> CaptionSource.Offline
  }
