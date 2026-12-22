package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageOpenError
import io.github.minhhoang2608.devcaption.domain.image.ImageProgress
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import io.github.minhhoang2608.devcaption.domain.image.ImageSource
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslator
import io.github.minhhoang2608.devcaption.domain.image.LayoutKind
import io.github.minhhoang2608.devcaption.domain.image.LayoutParser
import io.github.minhhoang2608.devcaption.domain.image.TextRecognizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Fake [ImageTranslator]: Reading, Translating, Done, with a delay per step so cancel is testable.
 */
class FakeImageTranslator(
  private val source: ImageSource,
  private val recognizer: TextRecognizer,
  private val stepDelayMillis: Long = 300,
  private val translations: Map<String, String> = FIXTURE_TRANSLATIONS,
  /** When set, the flow emits [ImageProgress.Failed] with this after Translating. */
  var failWith: Throwable? = null,
  /** When set, blocks come from this AI layout fixture (and the result is [LayoutKind.AI]). */
  private val layout: LayoutScenario? = null,
  /** False means the image may not go to the vision AI: the layout fixture is then not used. */
  private val canSendImage: suspend () -> Boolean = { true },
) : ImageTranslator {
  override fun translate(ref: ImageRef, direction: Direction?): Flow<ImageProgress> = flow {
    emit(ImageProgress.Reading)
    delay(stepDelayMillis)
    val image =
      try {
        source.open(ref)
      } catch (_: ImageOpenError) {
        emit(ImageProgress.OpenFailed)
        return@flow
      }
    val recognized = recognizer.recognize(image)
    val useLayout = layout != null && canSendImage()
    val lines = if (useLayout) layoutLines(layout!!) else recognized
    if (lines.isEmpty()) {
      emit(ImageProgress.NoText)
      return@flow
    }
    if (useLayout) {
      emit(ImageProgress.Layouting)
      delay(stepDelayMillis)
    }
    emit(ImageProgress.Translating)
    delay(stepDelayMillis)
    failWith?.let {
      emit(ImageProgress.Failed(it))
      return@flow
    }
    val blocks =
      if (useLayout) {
        val parsed = LayoutParser.parse(layoutReply(layout!!), lines).orEmpty()
        parsed.map {
          it.copy(translation = if (it.translatable) translateText(it.text) else it.text)
        }
      } else {
        lines.map { line ->
          val translated =
            if (line.text == FakeTextRecognizer.CODE_LINE) line.text else translateText(line.text)
          ImageBlock(listOf(line), translation = translated)
        }
      }
    emit(
      ImageProgress.Done(
        ImageTranslation(
          blocks,
          layoutKind = if (useLayout) LayoutKind.AI else LayoutKind.SIMPLE,
          source = TranslationSource.OPENROUTER,
          direction = direction ?: Direction.EN_VI,
        )
      )
    )
  }

  private fun translateText(text: String) = translations[text] ?: "vi:$text"

  private fun layoutLines(scenario: LayoutScenario) =
    if (scenario == LayoutScenario.BLOG) LayoutFixtures.BLOG_LINES else LayoutFixtures.CHAT_LINES

  private fun layoutReply(scenario: LayoutScenario) =
    if (scenario == LayoutScenario.BLOG) LayoutFixtures.BLOG_REPLY else LayoutFixtures.CHAT_REPLY

  companion object {
    val FIXTURE_TRANSLATIONS =
      mapOf(
        "Your session has expired. Sign in again to continue." to
          "Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại để tiếp tục."
      )
  }
}
