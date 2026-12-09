package io.github.minhhoang2608.devcaption.domain

/** Exports the whole glossary as CSV text, in a stable order. */
class ExportGlossary(private val repo: GlossaryRepository) {
  suspend operator fun invoke(): String = GlossaryCsv.export(repo.all().sortedBy { it.term.fold() })
}
