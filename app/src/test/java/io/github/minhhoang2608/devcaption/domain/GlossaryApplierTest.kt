package io.github.minhhoang2608.devcaption.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GlossaryApplierTest {
  private fun e(term: String, tr: String = "x", keep: Boolean = false) =
    GlossaryEntry(term = term, translation = tr, keepEnglish = keep)

  private val glossary =
    listOf(
      e("deploy", keep = true),
      e("pull request", keep = true),
      e("request", "yêu cầu"),
      e("requirement", "yêu cầu"),
    )

  private fun terms(text: String, g: List<GlossaryEntry> = glossary) =
    GlossaryApplier.match(text, g).map { it.term }

  @Test
  fun emptyGlossaryAndEmptyText() {
    assertEquals(emptyList<Any>(), terms("deploy now", emptyList()))
    assertEquals(emptyList<Any>(), GlossaryApplier.promptLines("deploy", emptyList()))
    val m = GlossaryApplier.maskForOffline("deploy", emptyList())
    assertEquals("deploy", m.masked)
    assertEquals(emptyList<Any>(), m.terms)
    assertEquals(emptyList<Any>(), terms(""))
  }

  @Test
  fun blankTermIgnoredAndDuplicatesCollapse() {
    assertEquals(listOf("deploy"), terms("Deploy DEPLOY", listOf(e(" "), e("deploy"), e("DEPLOY"))))
  }

  @Test
  fun overlappingTermsLongestWins() {
    assertEquals(listOf("pull request"), terms("pull request"))
    assertEquals(listOf("requirement"), terms("requirement"))
    assertEquals(2, GlossaryApplier.occurrences("pull request, request", glossary).size)
  }

  @Test
  fun punctuationAndTextEdges() {
    assertEquals(listOf("deploy"), terms("deploy"))
    assertEquals(listOf("deploy"), terms("(deploy)"))
    assertEquals(emptyList<Any>(), terms("pre-deploy"))
    assertEquals(emptyList<Any>(), terms("deployở"))
  }

  @Test
  fun placeholdersAreOpaque() {
    assertEquals(emptyList<Any>(), terms("⟦deploy⟧"))
    assertEquals(listOf("deploy"), terms("⟦0⟧deploy"))
  }

  @Test
  fun restoreEdgeCases() {
    val t = listOf(OfflineTerm("a", "A"), OfflineTerm("b", "⟦G0⟧"))
    assertEquals(
      "B A A",
      GlossaryApplier.restoreAfterOffline("B ⟦G0⟧ ⟦G0⟧", listOf(t[0])).replace("B", "B"),
    )
    assertEquals("⟦G9⟧", GlossaryApplier.restoreAfterOffline("⟦G9⟧", t))
    assertEquals("⟦G0⟧ A", GlossaryApplier.restoreAfterOffline("⟦G1⟧ ⟦G0⟧", t))
    assertEquals("A", GlossaryApplier.restoreAfterOffline("⟦G0⟧", t))
  }

  @Test
  fun restoreAcceptsPlaceholdersChangedByTheEngine() {
    val t = listOf(OfflineTerm("Kubernetes", "Kubernetes"), OfflineTerm("cache", "bộ nhớ đệm"))
    assertEquals("thành Kubernetes", GlossaryApplier.restoreAfterOffline("thành ⟦g0⟧", t))
    assertEquals(
      "Kubernetes, bộ nhớ đệm, bộ nhớ đệm",
      GlossaryApplier.restoreAfterOffline("⟦ G0 ⟧, ⟦G 1⟧, ⟦ g1⟧", t),
    )
    assertEquals("⟦g7⟧", GlossaryApplier.restoreAfterOffline("⟦g7⟧", t))
    assertEquals("⟦0⟧ ⟦x0⟧", GlossaryApplier.restoreAfterOffline("⟦0⟧ ⟦x0⟧", t))
  }
}
