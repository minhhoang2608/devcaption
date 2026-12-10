package io.github.minhhoang2608.devcaption.ui.processtext

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.Language
import io.github.minhhoang2608.devcaption.domain.LanguageDetector
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.ui.translate.Clipboard
import io.github.minhhoang2608.devcaption.ui.translate.IncomingTextBus
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Floating window shown from the text-selection menu: translate once, copy, or open in Dịch. */
class ProcessTextViewModel(
  private val engine: TranslateEngine,
  private val usageCounter: UsageCounter,
  private val clipboard: Clipboard,
  private val clock: Clock,
  private val bus: IncomingTextBus,
) : ViewModel() {
  private val _state = MutableStateFlow(ProcessTextUiState())
  val state: StateFlow<ProcessTextUiState> = _state

  private val _events = Channel<ProcessTextEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  private var started: String? = null

  /** Idempotent per text, so a rotation does not translate (and count) twice. */
  fun start(text: String) {
    if (started == text) return
    started = text
    val direction =
      if (LanguageDetector.detect(text) == Language.VI) Direction.VI_EN else Direction.EN_VI
    _state.value = ProcessTextUiState(source = text, loading = true)
    viewModelScope.launch {
      try {
        val out = engine.translate(text, direction)
        val now = clock.instant()
        when (out.source) {
          TranslationSource.OPENROUTER -> usageCounter.record(now)
          TranslationSource.MLKIT -> usageCounter.recordOffline(now)
        }
        _state.update { it.copy(result = out, loading = false, error = null) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update { it.copy(loading = false, error = TranslateErrorKind.from(e)) }
      }
    }
  }

  fun onCopy() {
    val result = _state.value.result ?: return
    clipboard.setText(result.text)
    _events.trySend(ProcessTextEvent.Copied)
  }

  fun onOpenInApp() {
    val current = _state.value
    if (current.source.isEmpty()) return
    bus.publish(current.source, autoTranslate = false, preset = current.result)
    _events.trySend(ProcessTextEvent.OpenInApp)
  }

  companion object {
    fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        ProcessTextViewModel(
          container.translateEngine,
          container.usageCounter,
          container.clipboard,
          container.clock,
          container.incomingTextBus,
        )
      }
    }
  }
}
