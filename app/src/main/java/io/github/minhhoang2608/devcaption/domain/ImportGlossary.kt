package io.github.minhhoang2608.devcaption.domain

data class ImportResult(
  val added: Int,
  val updated: Int,
  val skipped: Int,
  val errors: List<GlossaryCsv.CsvRowError>,
)

/** Imports CSV text into the glossary, updating entries whose term already exists. */
class ImportGlossary(private val repo: GlossaryRepository) {
  suspend operator fun invoke(text: String): ImportResult {
    val parsed = GlossaryCsv.parse(text)
    val seen = repo.all().map { it.term.trim().fold() }.toMutableSet()
    var added = 0
    var updated = 0
    for (entry in parsed.entries) {
      if (seen.add(entry.term.trim().fold())) added++ else updated++
      repo.upsertByTerm(entry.copy(id = 0))
    }
    return ImportResult(added, updated, parsed.errors.size, parsed.errors)
  }
}
