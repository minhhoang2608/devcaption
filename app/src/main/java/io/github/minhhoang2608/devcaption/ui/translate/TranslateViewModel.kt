package io.github.minhhoang2608.devcaption.ui.translate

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
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TranslateViewModel(
  private val engine: TranslateEngine,
  private val usageCounter: UsageCounter,
  private val clipboard: Clipboard,
  private val clock: Clock,
) : ViewModel() {
  private val _state = MutableStateFlow(TranslateUiState())
  val state: StateFlow<TranslateUiState> = _state

  private val _events = Channel<TranslateEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  init {
    viewModelScope.launch { refreshUsage() }
  }

  private suspend fun refreshUsage() {
    val usage = usageCounter.usage(clock.instant())
    _state.update { it.copy(usage = usage) }
  }

  fun onInputChange(value: String) {
    _state.update { it.copy(input = value) }
  }

  fun onTranslate() {
    val current = _state.value
    if (!current.canTranslate) return
    val direction =
      if (LanguageDetector.detect(current.input) == Language.VI) Direction.VI_EN
      else Direction.EN_VI
    _state.update { it.copy(loading = true, error = null, warning = null, direction = direction) }
    viewModelScope.launch {
      try {
        val out = engine.translate(current.input, direction)
        val now = clock.instant()
        when (out.source) {
          TranslationSource.OPENROUTER -> usageCounter.record(now)
          TranslationSource.MLKIT -> usageCounter.recordOffline(now)
        }
        _state.update {
          it.copy(
            result = out.text,
            source = out.source,
            loading = false,
            error = null,
            warning = out.warning,
          )
        }
        refreshUsage()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _state.update {
          it.copy(loading = false, warning = null, error = TranslateErrorKind.from(e))
        }
      }
    }
  }

  fun onSwap() {
    _state.update {
      it.copy(
        direction = if (it.direction == Direction.EN_VI) Direction.VI_EN else Direction.EN_VI,
        input = it.result,
        result = it.input,
        source = null,
        error = null,
        warning = null,
      )
    }
  }

  fun onCopy() {
    val result = _state.value.result
    if (result.isEmpty()) return
    clipboard.setText(result)
    _events.trySend(TranslateEvent.Copied)
  }

  fun onOpenSettings() {
    _events.trySend(TranslateEvent.OpenSettings)
  }

  fun onErrorDismiss() {
    _state.update { it.copy(error = null) }
  }

  companion object {
    fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        TranslateViewModel(
          container.translateEngine,
          container.usageCounter,
          container.clipboard,
          container.clock,
        )
      }
    }
  }
}
