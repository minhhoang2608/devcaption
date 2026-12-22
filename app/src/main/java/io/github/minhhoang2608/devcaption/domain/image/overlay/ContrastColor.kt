package io.github.minhhoang2608.devcaption.domain.image.overlay

import kotlin.math.pow

/** WCAG 2.x contrast helpers and the black-or-white text colour choice. */
object ContrastColor {
  const val BLACK: Int = 0xFF000000.toInt()
  const val WHITE: Int = 0xFFFFFFFF.toInt()

  fun relativeLuminance(argb: Int): Double {
    fun channel(shift: Int): Double {
      val c = ((argb shr shift) and 0xFF) / 255.0
      return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
  }

  fun contrast(a: Int, b: Int): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
  }

  /** Black or white, whichever reads better on [cover]. */
  fun pick(cover: Int): Int = if (contrast(cover, BLACK) >= contrast(cover, WHITE)) BLACK else WHITE
}
