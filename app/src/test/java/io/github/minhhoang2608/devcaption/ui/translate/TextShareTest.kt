package io.github.minhhoang2608.devcaption.ui.translate

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TextShareTest {
  private val app = ApplicationProvider.getApplicationContext<Application>()
  private val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

  @Test
  fun share_opensTheAndroidShareSheetWithTheTranslation() {
    TextShare.share(app, "Triển khai thất bại.")
    val chooser = shadowOf(app).nextStartedActivity
    assertEquals(Intent.ACTION_CHOOSER, chooser.action)
    val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
    assertEquals(Intent.ACTION_SEND, send.action)
    assertEquals("text/plain", send.type)
    assertEquals("Triển khai thất bại.", send.getStringExtra(Intent.EXTRA_TEXT))
  }

  @Test
  fun readClipboardText_returnsTextOnly() {
    assertNull(readClipboardText(app))
    clipboard.setPrimaryClip(ClipData.newPlainText("t", "npm ci"))
    assertEquals("npm ci", readClipboardText(app))
    clipboard.setPrimaryClip(ClipData.newRawUri("u", Uri.parse("content://x/image.png")))
    assertNull(readClipboardText(app))
  }
}
