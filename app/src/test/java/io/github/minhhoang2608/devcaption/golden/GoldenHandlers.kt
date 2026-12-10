package io.github.minhhoang2608.devcaption.golden

import kotlinx.serialization.json.JsonObject

/** Runs one golden case: takes `input`, returns the value compared with `expected`. */
typealias GoldenHandler = (input: JsonObject) -> JsonObject

/**
 * Handlers keyed by domain folder (`protected-segments`, `glossary`, `prompt`, `fallback`,
 * `caption-queue`, `rate-limit`, `usage-day`). A domain ticket adds one entry, for example
 * `"rate-limit" to ::rateLimitCase`. The handler dispatches on `input.op` itself and returns
 * `{"error": "<code>"}` when the logic fails with an error code.
 */
object GoldenHandlers {
  val registry: Map<String, GoldenHandler> =
    mapOf(
      "protected-segments" to ::protectedSegmentsCase,
      "glossary" to ::glossaryCase,
      "rate-limit" to ::rateLimitCase,
      "prompt" to ::promptCase,
      "caption-queue" to ::captionQueueCase,
      "usage-day" to ::usageDayCase,
      "fallback" to ::fallbackCase,
    )
}
