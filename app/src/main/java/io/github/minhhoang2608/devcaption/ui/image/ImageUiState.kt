package io.github.minhhoang2608.devcaption.ui.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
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
  /** Block index of the piece whose sheet is open. */
  val selectedPiece: Int? = null,
  /** The chosen image, shown while it is processed; null until decoded. */
  val picture: ImagePicture? = null,
  /** True when a vision model lays the image out; false hides that step. */
  val usesAiLayout: Boolean = false,
) {
  /** The block of [selectedPiece]. */
  val selectedBlock: ImageBlock?
    get() = selectedPiece?.let { result?.blocks?.getOrNull(it) }

  /** Cancel is offered only while work is running. */
  val inProgress: Boolean
    get() =
      step == ImageStep.Reading || step == ImageStep.Layouting || step == ImageStep.Translating

  /** The steps this image goes through, in order. */
  val processingSteps: List<ImageStep>
    get() =
      listOfNotNull(
        ImageStep.Reading,
        ImageStep.Layouting.takeIf { usesAiLayout || step == ImageStep.Layouting },
        ImageStep.Translating,
      )
}

/** One-off things the screen reacts to. */
enum class ImageEvent {
  Copied,
  PickAnother,
  Close,
}
