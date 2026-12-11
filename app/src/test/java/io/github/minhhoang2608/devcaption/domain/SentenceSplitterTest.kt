package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SentenceSplitterTest {
  private fun split(text: String) = SentenceSplitter.split(text)

  @Test
  fun splitsAtSentenceEndsAndKeepsOpenTail() {
    assertEquals(
      listOf(
        SentencePiece("work.", true),
        SentencePiece("Claude brings AI intelligence, but you bring", false),
      ),
      split("work. Claude brings AI intelligence, but you bring"),
    )
  }

  @Test
  fun questionExclamationEllipsisAndClosingQuote() {
    assertEquals(
      listOf(
        SentencePiece("Ready?", true),
        SentencePiece("Go!", true),
        SentencePiece("Well…", true),
        SentencePiece("He said \"done.\"", true),
      ),
      split("Ready? Go! Well… He said \"done.\""),
    )
  }

  @Test
  fun dotsInsideTokensAreNotSentenceEnds() {
    assertEquals(
      listOf(SentencePiece("Bump it to 3.5 in build.gradle and v1.2.0 then", false)),
      split("Bump it to 3.5 in build.gradle and v1.2.0 then"),
    )
  }

  @Test
  fun lonePunctuationClosesPiece() {
    assertEquals(listOf(SentencePiece("?", true)), split("?"))
    assertEquals(emptyList<SentencePiece>(), split("   "))
  }
}
