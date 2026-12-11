package io.github.minhhoang2608.devcaption.domain

/**
 * Fills the glossary with the built-in IT terms. The first run adds every entry; after an app
 * update only entries whose `since` version is newer than the seeded version are added, so a term
 * the user deleted is not brought back.
 */
class GlossarySeeder(
  private val repo: GlossaryRepository,
  private val flag: SeedFlag,
  private val loadSeed: () -> String,
) {
  suspend fun seedIfNeeded() {
    val seeded = flag.seededVersion()
    val seed = GlossarySeed.parseVersioned(loadSeed())
    val latest = seed.maxOfOrNull { it.since } ?: 1
    if (seeded >= latest) return
    val present = repo.all().mapTo(HashSet()) { it.term.fold() }
    for (item in seed) {
      if (item.since <= seeded) continue
      // Never overwrite a user entry, even if the flag was lost.
      if (present.add(item.entry.term.fold())) repo.upsertByTerm(item.entry)
    }
    flag.markSeeded(latest)
  }
}
