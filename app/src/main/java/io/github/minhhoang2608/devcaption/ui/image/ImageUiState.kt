package io.github.minhhoang2608.devcaption.ui.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.ui.translate.TranslateErrorKind

/** Where the image translation is. */
enum class ImageStep {
  Reading,
  Layouting,
  Translating,
  Done,
  NoText,
  OpenFailed,
  Failed,
}

/** The two ways to show one [ImageTranslation]. */
enum class ImageView {
  Layout,
  Overlay,
}

data class ImageUiState(
  val step: ImageStep = ImageStep.Reading,
  val direction: Direction = Direction.EN_VI,
  val result: ImageTranslation? = null,
  val usage: UsageToday? = null,
  val error: TranslateErrorKind? = null,
  /** Asked once, before the first image is sent to an AI model. */
  val showConsentDialog: Boolean = false,
  val view: ImageView = ImageView.Layout,
  /** Picture and plan of the overlay; null until it is first shown (or while it is rebuilt). */
  val overlay: OverlayContent? = null,
  /** Block index of the piece the user tapped in the overlay. */
  val selectedPiece: Int? = null,
) {
  /** Cancel is offered only while work is running. */
  val inProgress: Boolean
    get() =
      step == ImageStep.Reading || step == ImageStep.Layouting || step == ImageStep.Translating
}

/** One-off things the screen reacts to. */
enum class ImageEvent {
  Copied,
  PickAnother,
  Close,
}
