package io.github.minhhoang2608.devcaption.ui.image

/**
 * Zoom and pan of the overlay as a pure transform. The content is [viewW] x [viewH] at scale 1 and
 * the transform is applied around its centre, so the offset is in screen pixels from that centre.
 */
data class ZoomPan(val scale: Float = MIN_SCALE, val offsetX: Float = 0f, val offsetY: Float = 0f) {

  /** Multiplies the scale by [factor] while the content point under ([focalX], [focalY]) stays. */
  fun zoomAt(factor: Float, focalX: Float, focalY: Float, viewW: Float, viewH: Float): ZoomPan {
    val newScale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
    val ratio = newScale / scale
    // Focal point relative to the view centre; content moves so that point stays put.
    val fx = focalX - viewW / 2f
    val fy = focalY - viewH / 2f
    return ZoomPan(newScale, fx - (fx - offsetX) * ratio, fy - (fy - offsetY) * ratio)
      .clamp(viewW, viewH)
  }

  /** Moves the content by ([dx], [dy]) screen pixels, never leaving a blank edge. */
  fun panBy(dx: Float, dy: Float, viewW: Float, viewH: Float): ZoomPan =
    copy(offsetX = offsetX + dx, offsetY = offsetY + dy).clamp(viewW, viewH)

  /** Keeps the scale in range and the content covering the viewport (offset 0 at scale 1). */
  fun clamp(viewW: Float, viewH: Float): ZoomPan {
    val s = scale.coerceIn(MIN_SCALE, MAX_SCALE)
    val maxX = viewW * (s - 1f) / 2f
    val maxY = viewH * (s - 1f) / 2f
    // `+ 0f` turns a negative zero into 0f.
    return ZoomPan(s, offsetX.coerceIn(-maxX, maxX) + 0f, offsetY.coerceIn(-maxY, maxY) + 0f)
  }

  companion object {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 5f
  }
}
