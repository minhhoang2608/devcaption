package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.image.LayoutFailure
import io.github.minhhoang2608.devcaption.domain.image.LayoutParser
import io.github.minhhoang2608.devcaption.domain.image.LayoutResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FakeLayoutAnalyzerTest {
  private val image = FakeLoadedImage(100, 100)

  private suspend fun run(s: LayoutScenario) =
    FakeLayoutAnalyzer(s).analyze(image, LayoutFixtures.CHAT_LINES)

  @Test
  fun scenariosReturnTheirFixtures() = runTest {
    val chat = run(LayoutScenario.CHAT) as LayoutResult.Reply
    assertNotNull(LayoutParser.parse(chat.json, LayoutFixtures.CHAT_LINES))
    val blog = run(LayoutScenario.BLOG) as LayoutResult.Reply
    assertNotNull(LayoutParser.parse(blog.json, LayoutFixtures.BLOG_LINES))
    val bad = run(LayoutScenario.MALFORMED) as LayoutResult.Reply
    assertNull(LayoutParser.parse(bad.json, LayoutFixtures.CHAT_LINES))
    assertEquals(LayoutResult.Failed(LayoutFailure.TIMEOUT), run(LayoutScenario.TIMEOUT))
  }

  @Test
  fun countsCalls() = runTest {
    val fake = FakeLayoutAnalyzer()
    fake.analyze(image, emptyList())
    assertEquals(1, fake.calls)
  }
}
