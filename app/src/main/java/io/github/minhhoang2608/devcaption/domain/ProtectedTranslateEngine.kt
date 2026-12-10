package io.github.minhhoang2608.devcaption.domain

/**
 * Wraps an engine so technical segments never reach it: masks before, restores byte for byte after.
 * If the engine damages a placeholder the call fails with [PlaceholderMismatch] (no partial
 * result).
 */
class ProtectedTranslateEngine(internal val inner: TranslateEngine) : TranslateEngine {
  override suspend fun translate(text: String, direction: Direction): TranslateResult =
    protectedTranslate(text) { inner.translate(it, direction) }
}

/** Same mask/restore layer for an engine that takes the model per call. */
class ProtectedModelTranslateEngine(private val inner: ModelTranslateEngine) :
  ModelTranslateEngine {
  override suspend fun translate(
    text: String,
    direction: Direction,
    model: String,
  ): TranslateResult = protectedTranslate(text) { inner.translate(it, direction, model) }
}

private suspend fun protectedTranslate(
  text: String,
  call: suspend (String) -> TranslateResult,
): TranslateResult {
  val masked = ProtectedSegments.mask(text)
  if (masked.segments.isEmpty()) return call(text)
  val result = call(masked.text)
  return when (val restored = ProtectedSegments.restore(result.text, masked.segments)) {
    is RestoreResult.Ok -> result.copy(text = restored.text)
    is RestoreResult.Invalid -> throw PlaceholderMismatch(restored.error, restored.index)
  }
}
