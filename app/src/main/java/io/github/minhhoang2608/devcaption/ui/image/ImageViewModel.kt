package io.github.minhhoang2608.devcaption.ui.image

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.image.ImageProgress
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslator
import io.github.minhhoang2608.devcaption.ui.translate.Clipboard
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class ImageViewModel(
  private val ref: ImageRef,
  private val translator: ImageTranslator,
  private val usageCounter: UsageCounter,
  private val clock: Clock,
  private val clipboard: Clipboard,
  /** Deletes the temp copy of the image; called once when the screen is left. */
  private val cleanup: suspend (ImageRef) -> Unit,
) : ViewModel() {
  private val _state = MutableStateFlow(ImageUiState())
  val state: StateFlow<ImageUiState> = _state

  private val _events = Channel<ImageEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  private var job: Job? = null
  private var cleaned = false

  init {
    translate(null)
  }

  private fun translate(direction: Direction?) {
    job?.cancel()
    job =
      viewModelScope.launch {
        try {
          translator.translate(ref, direction).collect { onProgress(it) }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          _state.update { it.copy(step = ImageStep.Failed, error = TranslateErrorKind.from(e)) }
        }
      }
  }

  private suspend fun onProgress(progress: ImageProgress) {
    when (progress) {
      ImageProgress.Reading ->
        // A swap re-translates without reading again: keep showing "Đang dịch…".
        _state.update { if (it.result != null) it else it.copy(step = ImageStep.Reading) }
      ImageProgress.Translating ->
        _state.update { it.copy(step = ImageStep.Translating, error = null) }
      is ImageProgress.Done -> {
        _state.update {
          it.copy(
            step = ImageStep.Done,
            result = progress.result,
            direction = progress.result.direction,
            error = null,
          )
        }
        _state.update { it.copy(usage = usageCounter.usage(clock.instant())) }
      }
      ImageProgress.NoText -> _state.update { it.copy(step = ImageStep.NoText, result = null) }
      ImageProgress.OpenFailed ->
        _state.update { it.copy(step = ImageStep.OpenFailed, result = null) }
      is ImageProgress.Failed ->
        _state.update {
          it.copy(
            step = ImageStep.Failed,
            error = progress.error?.let(TranslateErrorKind::from) ?: TranslateErrorKind.NETWORK,
          )
        }
    }
  }

  /** Stops the work and leaves the screen. */
  fun onCancel() {
    job?.cancel()
    _events.trySend(ImageEvent.Close)
  }

  /** Flips the direction and translates again, without showing the reading step. */
  fun onSwap() {
    val current = _state.value
    val result = current.result ?: return
    val flipped = if (result.direction == Direction.EN_VI) Direction.VI_EN else Direction.EN_VI
    _state.update { it.copy(step = ImageStep.Translating, direction = flipped, error = null) }
    translate(flipped)
  }

  fun onCopy() {
    val result = _state.value.result ?: return
    clipboard.setText(result.plainText())
    _events.trySend(ImageEvent.Copied)
  }

  fun onPickAnother() {
    _events.trySend(ImageEvent.PickAnother)
  }

  fun onErrorDismiss() {
    _state.update { it.copy(error = null) }
  }

  /** The screen left the composition: delete the temp file (once). */
  fun onLeave() {
    if (cleaned) return
    cleaned = true
    viewModelScope.launch { cleanup(ref) }
  }

  override fun onCleared() {
    if (cleaned) return
    cleaned = true
    // viewModelScope is already cancelled here.
    runBlocking { cleanup(ref) }
  }

  companion object {
    fun factory(container: AppContainer, ref: ImageRef): ViewModelProvider.Factory =
      viewModelFactory {
        initializer {
          ImageViewModel(
            ref,
            container.imageTranslator,
            container.usageCounter,
            container.clock,
            container.clipboard,
            container.imageTempCleanup,
          )
        }
      }
  }
}
