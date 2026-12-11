package io.github.minhhoang2608.devcaption.domain

/**
 * Remembers which version of the built-in glossary was seeded, so deleted entries stay deleted and
 * only terms added in a later version are seeded on upgrade.
 */
interface SeedFlag {
  /** Highest seed version already applied; 0 before the first run. */
  suspend fun seededVersion(): Int

  suspend fun markSeeded(version: Int)
}
