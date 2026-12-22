package io.github.minhhoang2608.devcaption.domain.image.overlay

import io.github.minhhoang2608.devcaption.domain.image.TextBox

/** Picks the colour that covers original text: the median of the pixels just outside the box. */
object CoverColor {
  private const val WHITE = 0xFFFFFFFF.toInt()

  /** Coordinates in a [thickness] px band just outside [box], clamped to the image. */
  fun ring(box: TextBox, width: Int, height: Int, thickness: Int = 3): List<Pair<Int, Int>> {
    val out = ArrayList<Pair<Int, Int>>()
    val l = box.left - thickness
    val t = box.top - thickness
    val r = box.right + thickness
    val b = box.bottom + thickness
    for (y in maxOf(t, 0) until minOf(b, height)) {
      for (x in maxOf(l, 0) until minOf(r, width)) {
        val inside = x >= box.left && x < box.right && y >= box.top && y < box.bottom
        if (!inside) out.add(x to y)
      }
    }
    return out
  }

  /** Median per channel of [pixelsAroundBox], opaque. Empty gives white. */
  fun sample(pixelsAroundBox: List<Int>): Int {
    if (pixelsAroundBox.isEmpty()) return WHITE
    fun median(shift: Int): Int {
      val v = pixelsAroundBox.map { (it shr shift) and 0xFF }.sorted()
      return v[v.size / 2]
    }
    return (0xFF shl 24) or (median(16) shl 16) or (median(8) shl 8) or median(0)
  }

  fun sample(source: PixelSource, box: TextBox): Int =
    sample(ring(box, source.width, source.height).map { (x, y) -> source.pixel(x, y) })
}
