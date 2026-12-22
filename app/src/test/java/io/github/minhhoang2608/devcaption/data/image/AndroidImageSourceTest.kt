package io.github.minhhoang2608.devcaption.data.image

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.domain.image.ImageOpenError
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AndroidImageSourceTest {
  private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
  private val source = AndroidImageSource(app.contentResolver)

  private fun open(uri: String) = runBlocking { withTimeout(10_000) { source.open(ImageRef(uri)) } }

  @Test
  fun missingFileIsImageOpenError() {
    val path = File(app.cacheDir, "missing-secret.png").toURI().toString()
    val e = assertThrows(ImageOpenError::class.java) { open(path) }
    assertFalse(e.message!!.contains("missing-secret"))
  }

  @Test
  fun contentUriWithoutProviderIsImageOpenError() {
    assertThrows(ImageOpenError::class.java) { open("content://no.such.provider/x") }
  }

  @Test
  fun randomBytesAreImageOpenError() {
    val f =
      File(app.cacheDir, "junk.bin").apply { writeBytes(ByteArray(512) { (it * 31).toByte() }) }
    assertThrows(ImageOpenError::class.java) { open(Uri.fromFile(f).toString()) }
  }

  @Test
  fun largeImageIsScaledToCap() {
    val f = File(app.cacheDir, "big.png")
    val bmp = Bitmap.createBitmap(3000, 1000, Bitmap.Config.ARGB_8888)
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val img = open(Uri.fromFile(f).toString())
    assertEquals(2560, maxOf(img.width, img.height))
  }
}
