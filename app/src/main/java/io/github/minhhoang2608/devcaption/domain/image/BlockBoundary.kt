package io.github.minhhoang2608.devcaption.domain.image

/**
 * The marker between blocks inside one translation turn. It is inline code, so `ProtectedSegments`
 * masks it like any technical segment and the engine chain restores it byte for byte; a boundary
 * lost by a model is a lost placeholder.
 */
internal object BlockBoundary {
  private val regex = Regex("\\s*`IMG_BLOCK_\\d+`\\s*")

  fun token(n: Int): String = "\n\n`IMG_BLOCK_$n`\n\n"

  /** Splits [text] on boundary tokens; a text without tokens gives one part. */
  fun split(text: String): List<String> = text.split(regex)

  /** The boundary tokens of [text], in order, exactly as written. */
  fun tokensIn(text: String): List<String> = regex.findAll(text).map { it.value }.toList()
}
