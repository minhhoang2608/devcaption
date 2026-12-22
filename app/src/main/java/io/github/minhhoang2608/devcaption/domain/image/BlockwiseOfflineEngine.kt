package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslateResult

/**
 * The offline step of the image chain: ML Kit translates block by block. A turn is split on its
 * block boundaries, every non-blank block goes alone to [inner] (which masks technical text), and
 * the results are joined with the same boundaries.
 */
class BlockwiseOfflineEngine(private val inner: TranslateEngine) : TranslateEngine {
  override suspend fun translate(text: String, direction: Direction): TranslateResult {
    val parts = BlockBoundary.split(text)
    if (parts.size == 1) return inner.translate(text, direction)
    val tokens = BlockBoundary.tokensIn(text)
    var last: TranslateResult? = null
    val out = StringBuilder()
    parts.forEachIndexed { i, part ->
      if (i > 0) out.append(tokens[i - 1])
      if (part.isBlank()) {
        out.append(part)
      } else {
        val r = inner.translate(part, direction)
        out.append(r.text)
        last = r
      }
    }
    val base = last ?: return inner.translate(text, direction)
    return base.copy(text = out.toString())
  }
}
