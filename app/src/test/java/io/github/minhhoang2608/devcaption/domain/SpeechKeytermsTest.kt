package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeechKeytermsTest {
  private fun entry(id: Long, term: String) = GlossaryEntry(id, term, "vi")

  @Test
  fun builtInNamesComeFirstAndClaudeCodeIsOneTerm() {
    val terms = SpeechKeyterms.select(listOf(entry(1, "deploy")))
    assertEquals(SpeechKeyterms.BUILT_IN, terms.take(SpeechKeyterms.BUILT_IN.size))
    assertTrue("Claude Code" in terms)
  }

  @Test
  fun aTermTheUserAddedLeadsTheSeedTerms() {
    val seed = (1L..200L).map { entry(it, "seed term $it") }
    val terms = SpeechKeyterms.select(seed + entry(500, "Hearth"))
    assertEquals("Hearth", terms[SpeechKeyterms.BUILT_IN.size])
  }

  @Test
  fun plainWordsComeAfterNamesAndPhrases() {
    val terms =
      SpeechKeyterms.select(listOf(entry(3, "cache"), entry(2, "pull request"), entry(1, "gRPC")))
    assertEquals(listOf("pull request", "gRPC", "cache"), terms.drop(SpeechKeyterms.BUILT_IN.size))
  }

  @Test
  fun duplicatesAreRemovedIgnoringCase() {
    val terms = SpeechKeyterms.select(listOf(entry(2, "claude code"), entry(1, "Webhook")))
    assertEquals(1, terms.count { it.equals("Claude Code", ignoreCase = true) })
    assertEquals("Claude Code", terms.first { it.equals("claude code", ignoreCase = true) })
  }

  @Test
  fun atMostFiftyTermsWithinTheTokenBudget() {
    val many = (1L..300L).map { entry(it, "Term number $it of the glossary") }
    val terms = SpeechKeyterms.select(many)
    assertTrue(terms.size <= SpeechKeyterms.MAX_TERMS)
    assertTrue(terms.sumOf { SpeechKeyterms.estimateTokens(it) } <= SpeechKeyterms.MAX_TOKENS)
  }

  @Test
  fun blankAndOverlongTermsAreSkipped() {
    val terms = SpeechKeyterms.select(listOf(entry(2, "  "), entry(1, "X".repeat(61))))
    assertEquals(SpeechKeyterms.BUILT_IN, terms)
  }

  @Test
  fun builtInNamesStayEnglishInTheOfflineEngineButPlainWordsAreLeftOut() {
    val masked =
      GlossaryApplier.maskForOffline(
        "Claude Code moves the cursor",
        SpeechKeyterms.KEEP_ENGLISH_ENTRIES,
      )
    assertEquals(listOf("Claude Code"), masked.terms.map { it.replacement })
    assertTrue(SpeechKeyterms.KEEP_ENGLISH_ENTRIES.all { it.keepEnglish })
  }
}
