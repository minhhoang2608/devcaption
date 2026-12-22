package io.github.minhhoang2608.devcaption.ui.translate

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
  private var pending: String? = null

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
}
