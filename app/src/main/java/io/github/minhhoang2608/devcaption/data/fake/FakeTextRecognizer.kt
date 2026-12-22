package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.image.LoadedImage
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.domain.image.TextRecognizer

/** Fake [TextRecognizer]: the fixture lines, or none in the EMPTY scenario. */
class FakeTextRecognizer(private val scenario: E2eImageScenario = E2eImageScenario.NORMAL) :
  TextRecognizer {
  /** Number of times [recognize] was called. */
  var calls: Int = 0
    private set

  override suspend fun recognize(image: LoadedImage): List<RecognizedLine> {
    calls++
    return if (scenario == E2eImageScenario.EMPTY) emptyList() else FIXTURE
  }

  companion object {
    const val CODE_LINE = "ERR_SESSION_401"

    val FIXTURE =
      listOf(
        RecognizedLine(
          1,
          "Your session has expired. Sign in again to continue.",
          TextBox(100, 100, 980, 160),
        ),
        RecognizedLine(2, CODE_LINE, TextBox(100, 200, 500, 260)),
      )
  }
}
