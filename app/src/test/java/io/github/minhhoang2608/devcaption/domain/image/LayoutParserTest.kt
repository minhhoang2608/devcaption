package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.data.fake.LayoutFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LayoutParserTest {
  private val lines = LayoutFixtures.BLOG_LINES
  private val plain = """{"blocks":[{"type":"heading","level":1,"lines":[1]}]}"""

  @Test
  fun fencedReplyParsesLikeUnfenced() {
    val expected = LayoutParser.parse(plain, lines)
    assertNotNull(expected)
    assertEquals(expected, LayoutParser.parse("```json\n$plain\n```", lines))
    assertEquals(expected, LayoutParser.parse("Here you go:\n```\n$plain\n```\nDone", lines))
  }

  @Test
  fun unusableRepliesReturnNull() {
    for (reply in listOf(LayoutFixtures.MALFORMED_REPLY, "[]", "{}", "", """{"blocks":5}""")) {
      assertNull(reply, LayoutParser.parse(reply, lines))
    }
  }
}
