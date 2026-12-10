package io.github.minhhoang2608.devcaption.domain

/** Fills the glossary with the built-in IT terms once, on first run. */
class GlossarySeeder(
  private val repo: GlossaryRepository,
  private val flag: SeedFlag,
  private val loadSeed: () -> String,
) {
  suspend fun seedIfNeeded() {
    if (flag.isSeeded()) return
    val seed = GlossarySeed.parse(loadSeed())
    val present = repo.all().mapTo(HashSet()) { it.term.fold() }
    for (entry in seed) {
      // Never overwrite a user entry, even if the flag was lost.
      if (present.add(entry.term.fold())) repo.upsertByTerm(entry)
    }
    flag.markSeeded()
  }
}
