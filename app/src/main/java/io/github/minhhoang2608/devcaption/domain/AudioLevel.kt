package io.github.minhhoang2608.devcaption.domain

import kotlin.math.sqrt

/** RMS of a PCM16 little-endian frame, normalised to 0f..1f. A trailing odd byte is ignored. */
fun rms(frame: ByteArray): Float {
  val n = frame.size / 2
  if (n == 0) return 0f
  var sum = 0.0
  for (i in 0 until n) {
    val s = ((frame[2 * i + 1].toInt() shl 8) or (frame[2 * i].toInt() and 0xFF)).toShort()
    val x = s / 32767.0
    sum += x * x
  }
  return sqrt(sum / n).toFloat().coerceIn(0f, 1f)
}
