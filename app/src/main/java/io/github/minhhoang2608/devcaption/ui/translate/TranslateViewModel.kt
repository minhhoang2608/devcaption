package io.github.minhhoang2608.devcaption.ui.translate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.Language
import io.github.minhhoang2608.devcaption.domain.LanguageDetector
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.UsageToday
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TranslateViewModel(
  private val engine: TranslateEngine,
  private val usageCounter: UsageCounter,
  private val clipboard: Clipboard,
  private val clock: Clock,
  private val settings: SettingsRepository,
  private val incoming: IncomingTextBus? = null,
  private val history: HistoryRepository? = null,
) : ViewModel() {
  private val _state = MutableStateFlow(TranslateUiState())
  val state: StateFlow<TranslateUiState> = _state

  private val _events = Channel<TranslateEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  init {
    viewModelScope.launch { refreshUsage() }
    incoming?.let { bus ->
      viewModelScope.launch {
        bus.pending.filterNotNull().collect {
          if (it.saved != null) showSaved(it.saved)
          else onIncomingText(it.text, it.autoTranslate, it.preset)
          bus.consume(it.id)
        }
      }
    }
    history?.let { repo ->
      viewModelScope.launch {
        repo.observe("", favoritesOnly = false).collect { rows ->
          val items = recentRows(rows)
          _state.update { s ->
            val id = s.historyId
            // Keep the star in step with the saved row; a missing row can only clear it.
            val fav =
              if (id == null) s.favorite else rows.firstOrNull { it.id == id }?.favorite == true
            s.copy(recent = items, favorite = fav)
          }
        }
      }
    }
    viewModelScope.launch {
      settings.settings
        .map { it.dailyCap }
        .distinctUntilChanged()
        .collect { cap -> _state.update { it.copy(dailyCap = cap) } }
    }
    viewModelScope.launch {
      settings.settings
        .map { it.keepTerms }
        .distinctUntilChanged()
        .collect { keep -> _state.update { it.copy(keepTerms = keep) } }
    }
    viewModelScope.launch {
      settings.settings
        .map { it.textEngine to it.offlineOnly }
        .distinctUntilChanged()
        .collect { (engine, offline) ->
          _state.update { it.copy(textEngine = engine, offlineOnly = offline) }
        }
    }
  }

  private var translateJob: Job? = null
  private var favoriteJob: Job? = null

  /** Replaces the screen content with text coming from outside (share, selection, floating). */
  fun onIncomingText(text: String, autoTranslate: Boolean, presetResult: TranslateResult? = null) {
    translateJob?.cancel()
    translateJob = null
    val direction =
      if (LanguageDetector.detect(text) == Language.VI) Direction.VI_EN else Direction.EN_VI
    val presetText = presetResult?.text.orEmpty()
    _state.update {
      it.copy(
        input = text,
        result = presetText,
        source = presetResult?.source,
        resultEngine = it.effectiveEngine,
        warning = presetResult?.warning,
        limitReached = false,
        error = null,
        loading = false,
        direction = if (presetResult != null) direction else it.direction,
        historyId = presetResult?.historyId,
        favorite = false,
      )
    }
    if (presetResult == null && autoTranslate) onTranslate()
  }

  fun onKeepTermsChange(keep: Boolean) {
    viewModelScope.launch { settings.setKeepTerms(keep) }
  }

  /** Picks the text translation engine; ignored while "Chỉ dùng offline" locks it to ML Kit. */
  fun onTextEngineChange(engine: TextEngine) {
    if (_state.value.offlineOnly && engine != TextEngine.MLKIT) return
    _state.update { it.copy(textEngine = engine) }
    viewModelScope.launch { settings.setTextEngine(engine) }
  }

  /** Live captions use the same daily limit, so the count may have changed. */
  fun onEngineSheetOpened() {
    viewModelScope.launch { refreshUsage() }
  }

  private suspend fun refreshUsage(): UsageToday {
    val usage = usageCounter.usage(clock.instant())
    _state.update { it.copy(usage = usage) }
    return usage
  }

  /** ✕ on the input card: back to the empty screen. */
  fun onClear() {
    translateJob?.cancel()
    translateJob = null
    _state.update {
      it.copy(
        input = "",
        result = "",
        source = null,
        loading = false,
        error = null,
        warning = null,
        limitReached = false,
        historyId = null,
        favorite = false,
      )
    }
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
    _state.update {
      it.copy(
        loading = true,
        error = null,
        warning = null,
        limitReached = false,
        direction = direction,
      )
    }
    translateJob =
      viewModelScope.launch {
        try {
          val out = engine.translate(current.input, direction)
          _state.update {
            it.copy(
              result = out.text,
              source = out.source,
              resultEngine = current.effectiveEngine,
              loading = false,
              error = null,
              warning = out.warning,
              historyId = out.historyId,
              favorite = false,
            )
          }
          val usage = refreshUsage()
          val limitReached =
            out.source == TranslationSource.MLKIT &&
              current.effectiveEngine == TextEngine.OPENROUTER &&
              usage.remaining <= 0
          _state.update { it.copy(limitReached = limitReached) }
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
      val direction = if (it.direction == Direction.EN_VI) Direction.VI_EN else Direction.EN_VI
      // Nothing to swap with yet: the typed text stays in the input.
      if (it.result.isEmpty()) return@update it.copy(direction = direction)
      it.copy(
        direction = direction,
        input = it.result,
        result = it.input,
        source = null,
        error = null,
        warning = null,
        limitReached = false,
        historyId = null,
        favorite = false,
      )
    }
  }

  fun onCopy() {
    val result = _state.value.result
    if (result.isEmpty()) return
    clipboard.setText(result)
    _events.trySend(TranslateEvent.Copied)
  }

  /** Marks or unmarks the shown result as a favourite in history. */
  fun onToggleFavorite() {
    val current = _state.value
    val id = current.historyId ?: return
    val repo = history ?: return
    if (favoriteJob?.isActive == true) return
    val favorite = !current.favorite
    favoriteJob =
      viewModelScope.launch {
        val updated = repo.setFavorite(id, favorite)
        _state.update {
          when {
            it.historyId != id -> it
            updated -> it.copy(favorite = favorite)
            else -> it.copy(favorite = false, historyId = null)
          }
        }
      }
  }

  /** Same as [onToggleFavorite]; the name used by the redesigned screen. */
  fun toggleFavourite() = onToggleFavorite()

  /** Same as [onTextEngineChange]; applies to the next translation. */
  fun setPreferredEngine(engine: TextEngine) = onTextEngineChange(engine)

  /** Puts clipboard text in the input without translating; empty clipboard emits an event. */
  fun pasteFromClipboard(text: String?) {
    if (text.isNullOrBlank()) {
      _events.trySend(TranslateEvent.ClipboardEmpty)
      return
    }
    _state.update { it.copy(input = text) }
  }

  /** Shows a saved recent translation without calling any engine. */
  fun openRecent(id: Long) {
    showSaved(_state.value.recent.firstOrNull { it.id == id } ?: return)
  }

  private fun showSaved(item: HistoryItem) {
    translateJob?.cancel()
    translateJob = null
    _state.update {
      it.copy(
        input = item.source,
        result = item.result,
        direction = item.direction,
        source = TranslationSource.entries.firstOrNull { s -> s.label == item.engine },
        resultEngine = it.effectiveEngine,
        historyId = item.id,
        favorite = item.favorite,
        error = null,
        warning = null,
        limitReached = false,
        loading = false,
      )
    }
  }

  fun onOpenSettings() {
    _events.trySend(TranslateEvent.OpenSettings)
  }

  fun onErrorDismiss() {
    _state.update { it.copy(error = null, warning = null, limitReached = false) }
  }

  companion object {
    fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        TranslateViewModel(
          container.translateEngine,
          container.usageCounter,
          container.clipboard,
          container.clock,
          container.settingsRepository,
          container.incomingTextBus,
          container.historyRepository,
        )
      }
    }
  }
}
