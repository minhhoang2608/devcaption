package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GlossaryHighlighterTest {
  private fun e(term: String) = GlossaryEntry(term = term, translation = "x")

  private fun shown(text: String, vararg terms: String) =
    GlossaryHighlighter.spans(text, terms.map(::e)).map { text.substring(it.start, it.end) }

  @Test
  fun threeTermsHaveCorrectOffsets() {
    val text = "Cần rollback deploy trước khi merge."
    val spans = GlossaryHighlighter.spans(text, listOf(e("rollback"), e("deploy"), e("merge")))
    assertEquals(listOf(4 to 12, 13 to 19, 30 to 35), spans.map { it.start to it.end })
    assertEquals(
      listOf("rollback", "deploy", "merge"),
      spans.map { text.substring(it.start, it.end) },
    )
    assertEquals("rollback", spans[0].term.term)
  }

  @Test
  fun offsetsAreUtf16AfterEmoji() {
    val text = "🚀 deploy"
    val s = GlossaryHighlighter.spans(text, listOf(e("deploy"))).single()
    assertEquals(3, s.start)
    assertEquals("deploy", text.substring(s.start, s.end))
  }

  @Test
  fun wholeWordAndCaseInsensitive() {
    assertTrue(shown("Deployment xong", "deploy").isEmpty())
    assertTrue(shown("redeploy và pre-deploy", "deploy").isEmpty())
    val s = GlossaryHighlighter.spans("DEPLOY xong", listOf(e("deploy"))).single()
    assertEquals(0, s.start)
    assertEquals(6, s.end)
  }

  @Test
  fun codeRegionsAreSkipped() {
    assertTrue(shown("Chạy `deploy` ngay", "deploy").isEmpty())
    val text = "```\ndeploy\n```\nrồi deploy"
    val s = GlossaryHighlighter.spans(text, listOf(e("deploy"))).single()
    assertEquals(text.lastIndexOf("deploy"), s.start)
    assertTrue(shown("Xem https://example.com/deploy/now", "deploy").isEmpty())
    assertTrue(shown("git deploy --force", "deploy").isEmpty())
  }

  @Test
  fun longestTermWinsRegardlessOfOrder() {
    val text = "Mở pull request rồi pull"
    for (terms in listOf(arrayOf("pull request", "pull"), arrayOf("pull", "pull request"))) {
      assertEquals(listOf("pull request", "pull"), shown(text, *terms))
    }
  }

  @Test
  fun edgeCases() {
    assertTrue(GlossaryHighlighter.spans("", listOf(e("a"))).isEmpty())
    assertTrue(GlossaryHighlighter.spans("deploy", emptyList()).isEmpty())
    assertTrue(shown("deploy", "").isEmpty())
    assertEquals(1, shown("Deploy xong", "deploy", "DEPLOY").size)
  }
}
