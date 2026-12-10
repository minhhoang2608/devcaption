package io.github.minhhoang2608.devcaption.domain

/**
 * Wraps an engine so technical segments never reach it: masks before, restores byte for byte after.
 * If the engine damages a placeholder it translates again chunk by chunk: only the prose between
 * segments is sent (no placeholder reaches the engine) and the original segments are put back in
 * order. If a chunk result still contains a placeholder marker the call fails with
 * [PlaceholderMismatch] (no partial result).
 */
class ProtectedTranslateEngine(internal val inner: TranslateEngine) : TranslateEngine {
  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val masked = ProtectedSegments.mask(text)
    if (masked.segments.isEmpty()) return inner.translate(text, direction)
    val result = inner.translate(masked.text, direction)
    return when (val restored = ProtectedSegments.restore(result.text, masked.segments)) {
      is RestoreResult.Ok -> result.copy(text = restored.text)
      is RestoreResult.Invalid -> translateChunks(masked, direction, restored)
    }
  }

  private suspend fun translateChunks(
    masked: Masked,
    direction: Direction,
    invalid: RestoreResult.Invalid,
  ): TranslateResult {
    val out = StringBuilder()
    var last: TranslateResult? = null
    var pos = 0
    suspend fun chunk(prose: String) {
      if (prose.isBlank()) {
        out.append(prose)
        return
      }
      val r = inner.translate(prose, direction)
      if (r.text.contains('⟦')) {
        throw PlaceholderMismatch(invalid.error, invalid.index)
      }
      // Keep the surrounding whitespace of the source chunk.
      val lead = prose.takeWhile { it.isWhitespace() }
      val trail = prose.takeLastWhile { it.isWhitespace() }
      out.append(lead).append(r.text.trim()).append(trail)
      last = r
    }
    masked.segments.forEachIndexed { i, segment ->
      val ph = ProtectedSegments.placeholder(i)
      val at = masked.text.indexOf(ph, pos)
      if (at < 0) throw PlaceholderMismatch(invalid.error, invalid.index)
      chunk(masked.text.substring(pos, at))
      out.append(segment)
      pos = at + ph.length
    }
    chunk(masked.text.substring(pos))
    val base = last ?: throw PlaceholderMismatch(invalid.error, invalid.index)
    return base.copy(text = out.toString())
  }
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
