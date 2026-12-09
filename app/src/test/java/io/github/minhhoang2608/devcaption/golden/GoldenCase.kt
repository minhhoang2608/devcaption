package io.github.minhhoang2608.devcaption.golden

import kotlinx.serialization.json.JsonObject

/** One fixture file under tests/golden. [domain] is the first folder under the root. */
data class GoldenCase(
  val domain: String,
  val relativePath: String,
  val name: String,
  val input: JsonObject,
  val expected: JsonObject,
)
