package io.github.minhhoang2608.devcaption.domain

/** Remembers that the built-in glossary was seeded, so deleted entries stay deleted. */
interface SeedFlag {
  suspend fun isSeeded(): Boolean

  suspend fun markSeeded()
}
