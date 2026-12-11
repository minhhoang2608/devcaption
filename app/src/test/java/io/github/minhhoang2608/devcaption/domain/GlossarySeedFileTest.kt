package io.github.minhhoang2608.devcaption.domain

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlossarySeedFileTest {
  private val file = File("src/main/assets/glossary-seed.json")

  private fun entries(): List<GlossaryEntry> {
    val text =
      Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(file.readBytes()))
        .toString()
    return GlossarySeed.parse(text)
  }

  @Test
  fun isValidUtf8WithAtLeast150Entries() {
    assertTrue(entries().size >= 150)
  }

  @Test
  fun hasNoDuplicateTerms() {
    val e = entries()
    assertEquals(e.size, e.map { it.term.trim().lowercase(Locale.ROOT) }.toSet().size)
    assertEquals(e.size, e.map { it.term.fold() }.toSet().size)
  }

  @Test
  fun hasNoBlankFieldsAndShortNotes() {
    for (e in entries()) {
      assertTrue(e.term, e.term.isNotBlank() && e.translation.isNotBlank())
      assertTrue(e.term, (e.note?.length ?: 0) <= 80)
    }
  }

  @Test
  fun sinceVersionsAreOneToThree() {
    val items = GlossarySeed.parseVersioned(file.readText())
    assertTrue(items.all { it.since in 1..3 })
  }

  @Test
  fun eachPluralMatchesItsSingular() {
    val items = GlossarySeed.parseVersioned(file.readText())
    val byTerm = items.associateBy { it.entry.term }
    val plurals = items.filter { it.since == 3 }
    assertTrue(plurals.size >= 90)
    for (p in plurals) {
      val singular = p.entry.note?.removePrefix("Số nhiều của ")
      val s = byTerm[singular]
      assertTrue(p.entry.term, s != null && s.since < 3)
      assertTrue(p.entry.term, p.entry.keepEnglish && s!!.entry.keepEnglish)
      assertEquals(p.entry.term, s!!.entry.translation, p.entry.translation)
    }
    for (t in listOf("pods", "containers", "pull requests", "unit tests", "sidecars")) {
      assertTrue(t, byTerm[t] != null)
    }
  }

  @Test
  fun pluralsAreProtectedOnBothPaths() {
    val text =
      "Some pods started failing and the containers restarted after the deployments rolled out."
    val lines = GlossaryApplier.promptLines(text, entries())
    for (t in listOf("pods", "containers", "deployments")) {
      assertTrue(lines.toString(), "- $t → giữ nguyên" in lines)
    }
    val masked = GlossaryApplier.maskForOffline(text, entries())
    assertTrue(masked.masked, "pods" !in masked.masked && "containers" !in masked.masked)
    assertEquals(text, GlossaryApplier.restoreAfterOffline(masked.masked, masked.terms))
  }

  @Test
  fun hasKeepEnglishKubernetesTerms() {
    val byTerm = entries().associateBy { it.term }
    for (t in NEW_K8S_TERMS) {
      assertTrue(t, byTerm[t]?.keepEnglish == true)
    }
  }

  @Test
  fun newTermsAreProtectedOnBothPaths() {
    val text =
      "Some pods started failing because the readiness probe failed before the Redis sidecar " +
        "was up. Add an init container that waits for Redis, then do a rollout restart."
    val lines = GlossaryApplier.promptLines(text, entries())
    for (t in listOf("readiness probe", "sidecar", "init container", "rollout")) {
      assertTrue(lines.toString(), "- $t → giữ nguyên" in lines)
    }
    val masked = GlossaryApplier.maskForOffline(text, entries())
    assertTrue(masked.masked, "readiness probe" !in masked.masked && "sidecar" !in masked.masked)
    val restored = GlossaryApplier.restoreAfterOffline(masked.masked, masked.terms)
    assertEquals(text, restored)
  }

  private companion object {
    val NEW_K8S_TERMS =
      listOf(
        "readiness probe",
        "liveness probe",
        "startup probe",
        "sidecar",
        "init container",
        "rollout",
        "namespace",
        "ingress",
        "deployment",
        "replica",
        "health check",
        "service mesh",
      )
  }
}
