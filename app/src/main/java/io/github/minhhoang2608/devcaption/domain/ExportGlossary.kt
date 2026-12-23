package io.github.minhhoang2608.devcaption.domain

/** Exports the whole glossary as CSV text, in a stable order. */
class ExportGlossary(private val repo: GlossaryRepository) {
  /** [csv] and the number of entries written into it, from one read of the glossary. */
  data class Result(val csv: String, val count: Int)

  suspend fun export(): Result {
    val entries = repo.all().sortedBy { it.term.fold() }
    return Result(GlossaryCsv.export(entries), entries.size)
  }

  suspend operator fun invoke(): String = export().csv
}
