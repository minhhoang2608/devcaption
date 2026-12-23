package io.github.minhhoang2608.devcaption.ui.image

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.AppContainer
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.ImageUploadPolicy
import io.github.minhhoang2608.devcaption.domain.SettingsRepository
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.VisionAiConsent
import io.github.minhhoang2608.devcaption.domain.image.ImageProgress
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslator
import io.github.minhhoang2608.devcaption.ui.translate.Clipboard
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ImageViewModel(
  private val ref: ImageRef,
  private val translator: ImageTranslator,
  private val usageCounter: UsageCounter,
  private val clock: Clock,
  private val clipboard: Clipboard,
  /** Deletes the temp copy of the image; called once when the ViewModel is cleared. */
  private val cleanup: suspend (ImageRef) -> Unit,
  /** Outlives the ViewModel, so the delete is not cancelled with [viewModelScope]. */
  private val cleanupScope: CoroutineScope,
  private val settings: SettingsRepository,
  private val overlayLoader: OverlayLoader,
) : ViewModel() {
  private val _state = MutableStateFlow(ImageUiState())
  val state: StateFlow<ImageUiState> = _state

  private val _events = Channel<ImageEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  private var job: Job? = null
  private var overlayJob: Job? = null
  private var pictureJob: Job? = null
  private var loadingFor: ImageTranslation? = null

  init {
    pictureJob =
      viewModelScope.launch {
        val picture = overlayLoader.picture(ref)
        _state.update { it.copy(picture = picture) }
      }
    // The first translation waits for the consent answer, so it already honours the choice.
    viewModelScope.launch {
      val consent = settings.settings.first().visionAiConsent
      if (consent == VisionAiConsent.UNSET) {
        _state.update { it.copy(showConsentDialog = true) }
      } else {
        translate(null)
      }
    }
  }

  /** Saves the answer of the consent dialog, then starts the translation. */
  fun onConsent(allow: Boolean) {
    if (!_state.value.showConsentDialog) return
    _state.update { it.copy(showConsentDialog = false) }
    viewModelScope.launch {
      settings.setVisionAiConsent(if (allow) VisionAiConsent.ALLOWED else VisionAiConsent.DENIED)
      translate(null)
    }
  }

  private fun translate(direction: Direction?) {
    job?.cancel()
    job =
      viewModelScope.launch {
        try {
          // A swap reuses the layout it already has.
          if (direction == null) {
            val usesAiLayout = canSendImage()
            _state.update { it.copy(usesAiLayout = usesAiLayout) }
          }
          translator.translate(ref, direction).collect { onProgress(it) }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          _state.update { it.copy(step = ImageStep.Failed, error = TranslateErrorKind.from(e)) }
        }
      }
  }

  /** The same rule the translator applies before it sends an image. */
  private suspend fun canSendImage(): Boolean {
    val s = settings.settings.first()
    return ImageUploadPolicy.canSend(s, s.offlineOnly, s.textEngine == TextEngine.MLKIT)
  }

  private suspend fun onProgress(progress: ImageProgress) {
    when (progress) {
      ImageProgress.Reading ->
        // A swap re-translates without reading again: keep showing "Đang dịch…".
        _state.update { if (it.result != null) it else it.copy(step = ImageStep.Reading) }
      ImageProgress.Layouting ->
        _state.update { it.copy(step = ImageStep.Layouting, usesAiLayout = true, error = null) }
      ImageProgress.Translating ->
        _state.update {
          // Reading went straight to translating: the layout step was skipped.
          val skippedLayout = it.step == ImageStep.Reading
          it.copy(
            step = ImageStep.Translating,
            usesAiLayout = it.usesAiLayout && !skippedLayout,
            error = null,
          )
        }
      is ImageProgress.Done -> {
        _state.update {
          it.copy(
            step = ImageStep.Done,
            result = progress.result,
            direction = progress.result.direction,
            error = null,
            overlay = null,
            selectedPiece = null,
          )
        }
        if (_state.value.view == ImageView.Overlay) loadOverlay()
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

  /** Switches how the same translation is drawn. Never translates and never touches usage. */
  fun onViewChange(view: ImageView) {
    _state.update { it.copy(view = view) }
    if (view == ImageView.Overlay) loadOverlay()
  }

  /** Opens the sheet with the original text of a piece of the overlay. */
  fun onPieceTap(blockIndex: Int) {
    _state.update { it.copy(selectedPiece = blockIndex) }
  }

  fun onPieceClose() {
    _state.update { it.copy(selectedPiece = null) }
  }

  /** Copies the translation of the open piece only. */
  fun onPieceCopy() {
    val block = _state.value.selectedBlock ?: return
    clipboard.setText(block.translation ?: block.text)
    _events.trySend(ImageEvent.Copied)
  }

  private fun loadOverlay() {
    val current = _state.value
    val result = current.result ?: return
    if (current.overlay != null) return
    if (overlayJob?.isActive == true && loadingFor === result) return
    overlayJob?.cancel()
    loadingFor = result
    overlayJob =
      viewModelScope.launch {
        val content = overlayLoader.load(ref, result)
        // Drop it when a newer result arrived while the picture was being measured.
        _state.update { if (it.result === result) it.copy(overlay = content) else it }
      }
  }

  /** Stops the work and leaves the screen. */
  fun onCancel() {
    job?.cancel()
    overlayJob?.cancel()
    pictureJob?.cancel()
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
    clipboard.setText(copyText(result))
    _events.trySend(ImageEvent.Copied)
  }

  fun onPickAnother() {
    _events.trySend(ImageEvent.PickAnother)
  }

  fun onErrorDismiss() {
    _state.update { it.copy(error = null) }
  }

  override fun onCleared() {
    // Not on a configuration change: the ViewModel survives it and the file is still needed.
    cleanupScope.launch { cleanup(ref) }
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
            container.imageCleanupScope,
            container.settingsRepository,
            container.overlayLoader,
          )
        }
      }
  }
}
