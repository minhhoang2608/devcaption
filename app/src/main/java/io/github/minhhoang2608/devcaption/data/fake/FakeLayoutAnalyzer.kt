package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.image.LayoutAnalyzer
import io.github.minhhoang2608.devcaption.domain.image.LayoutFailure
import io.github.minhhoang2608.devcaption.domain.image.LayoutResult
import io.github.minhhoang2608.devcaption.domain.image.LoadedImage
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine

enum class LayoutScenario {
  CHAT,
  BLOG,
  MALFORMED,
  TIMEOUT,
}

/** Fake [LayoutAnalyzer] answering with a fixture reply for the chosen [scenario]. */
class FakeLayoutAnalyzer(private val scenario: LayoutScenario = LayoutScenario.CHAT) :
  LayoutAnalyzer {
  /** Number of times [analyze] was called. */
  var calls: Int = 0
    private set

  override suspend fun analyze(image: LoadedImage, lines: List<RecognizedLine>): LayoutResult {
    calls++
    return when (scenario) {
      LayoutScenario.CHAT -> LayoutResult.Reply(LayoutFixtures.CHAT_REPLY)
      LayoutScenario.BLOG -> LayoutResult.Reply(LayoutFixtures.BLOG_REPLY)
      LayoutScenario.MALFORMED -> LayoutResult.Reply(LayoutFixtures.MALFORMED_REPLY)
      LayoutScenario.TIMEOUT -> LayoutResult.Failed(LayoutFailure.TIMEOUT)
    }
  }
}
