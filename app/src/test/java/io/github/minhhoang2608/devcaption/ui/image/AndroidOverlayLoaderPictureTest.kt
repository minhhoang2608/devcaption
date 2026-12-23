package io.github.minhhoang2608.devcaption.ui.image

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.image.AndroidImageSource
import io.github.minhhoang2608.devcaption.domain.image.ImageRef
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AndroidOverlayLoaderPictureTest {
  private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
  private val loader = AndroidOverlayLoader(AndroidImageSource(app.contentResolver), 1f)

  private fun picture(file: File) = runBlocking {
    withTimeout(10_000) { loader.picture(ImageRef(Uri.fromFile(file).toString())) }
  }

  private fun png(width: Int, height: Int) =
    File(app.cacheDir, "picture.png").also { file ->
      val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

  @Test
  fun bigImage_isScaledDown_andKeepsItsShape() {
    val picture = picture(png(2000, 1000))!!
    assertEquals(1280 to 640, picture.width to picture.height)
    assertEquals(1280 to 640, picture.image!!.width to picture.image!!.height)
  }

  @Test
  fun smallImage_isShownAsIs() {
    val picture = picture(png(300, 200))!!
    assertEquals(300 to 200, picture.image!!.width to picture.image!!.height)
  }

  @Test
  fun imageThatCannotBeOpened_hasNoPicture() {
    assertNull(picture(File(app.cacheDir, "missing.png")))
  }
}
