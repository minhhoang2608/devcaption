package io.github.minhhoang2608.devcaption.domain

/**
 * Wraps an engine so technical segments never reach it: masks before, restores byte for byte after.
 * If the engine damages a placeholder the call fails with [PlaceholderMismatch] (no partial
 * result).
 */
class ProtectedTranslateEngine(internal val inner: TranslateEngine) : TranslateEngine {
  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val masked = ProtectedSegments.mask(text)
    if (masked.segments.isEmpty()) return inner.translate(text, direction)
    val result = inner.translate(masked.text, direction)
    return when (val restored = ProtectedSegments.restore(result.text, masked.segments)) {
      is RestoreResult.Ok -> result.copy(text = restored.text)
      is RestoreResult.Invalid -> throw PlaceholderMismatch(restored.error, restored.index)
    }
  }
}
