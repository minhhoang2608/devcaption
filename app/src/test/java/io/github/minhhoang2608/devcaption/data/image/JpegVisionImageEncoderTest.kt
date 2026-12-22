package io.github.minhhoang2608.devcaption.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.minhhoang2608.devcaption.data.openrouter.JpegVisionImageEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class JpegVisionImageEncoderTest {
  private fun encode(w: Int, h: Int): ByteArray =
    JpegVisionImageEncoder.encode(
      BitmapLoadedImage(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888))
    )

  private fun decode(bytes: ByteArray) = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

  @Test
  fun largeImageIsScaledToLongEdge1280() {
    val bytes = encode(3000, 1500)
    assertEquals(0xFF, bytes[0].toInt() and 0xFF)
    assertEquals(0xD8, bytes[1].toInt() and 0xFF)
    val bmp = decode(bytes)
    assertEquals(1280, bmp.width)
    assertEquals(640, bmp.height)
  }

  @Test
  fun smallImageIsNotUpscaled() {
    val bmp = decode(encode(800, 600))
    assertEquals(800, bmp.width)
    assertEquals(600, bmp.height)
  }

  @Test
  fun noExifSegment() {
    val bytes = encode(3000, 1500)
    assertFalse(String(bytes, Charsets.ISO_8859_1).contains("Exif"))
    // Walk the marker segments until start of scan: no APP1 (0xFFE1) allowed.
    var i = 2
    while (i + 3 < bytes.size && (bytes[i].toInt() and 0xFF) == 0xFF) {
      val marker = bytes[i + 1].toInt() and 0xFF
      if (marker == 0xDA) break
      assertTrue("APP1 present", marker != 0xE1)
      i += 2 + (((bytes[i + 2].toInt() and 0xFF) shl 8) or (bytes[i + 3].toInt() and 0xFF))
    }
  }
}
