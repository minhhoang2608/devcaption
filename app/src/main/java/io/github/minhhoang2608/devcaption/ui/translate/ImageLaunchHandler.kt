package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.runtime.saveable.Saver

/** What to do after the camera or the picker returns. */
sealed interface ImageLaunch {
  data class Open(val uri: String) : ImageLaunch

  data object Cancelled : ImageLaunch
}

/**
 * Turns camera and picker results into [ImageLaunch]. Pure Kotlin. It never touches the typed text,
 * so cancelling keeps the input as it was. A cancelled capture deletes its temp file.
 */
class ImageLaunchHandler(private val deleteTemp: (String) -> Unit) {
  /** The camera Uri waiting for a result. Saved across process death by the screen. */
  var pending: String? = null
    private set

  /** Remembers the Uri handed to the camera. */
  fun onCaptureStarted(uri: String) {
    pending = uri
  }

  fun onCaptureResult(success: Boolean): ImageLaunch {
    val uri = pending
    pending = null
    if (success && uri != null) return ImageLaunch.Open(uri)
    if (uri != null) deleteTemp(uri)
    return ImageLaunch.Cancelled
  }

  fun onPickResult(uri: String?): ImageLaunch =
    if (uri == null) ImageLaunch.Cancelled else ImageLaunch.Open(uri)

  companion object {
    /** Saves [pending] so a photo taken while the process was killed is not lost. */
    fun saver(deleteTemp: (String) -> Unit): Saver<ImageLaunchHandler, String> =
      Saver(
        save = { it.pending ?: "" },
        restore = { saved ->
          ImageLaunchHandler(deleteTemp).also { if (saved.isNotEmpty()) it.onCaptureStarted(saved) }
        },
      )
  }
}
