package io.github.minhhoang2608.devcaption.ui.history

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TranscriptShareTest {
  private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

  @Test
  fun writeCacheFile_keepsContentBytes() {
    val text = "# Họp\n`kubectl get pods`\n"
    val f = TranscriptShare.writeCacheFile(context, "Hop.md", text)
    assertEquals(text, f.readText())
    assertEquals("exports", f.parentFile?.name)
  }

  @Test
  fun fileProviderUri_isContent() {
    val f = TranscriptShare.writeCacheFile(context, "Hop.md", "x")
    val uri = FileProvider.getUriForFile(context, TranscriptShare.authority(context), f)
    assertEquals("content", uri.scheme)
  }

  @Test
  fun shareIntent_grantsReadAccess() {
    val uri = Uri.parse("content://x.fileprovider/exports/x.md")
    val i = TranscriptShare.buildShareIntent(uri, "text/markdown")
    assertEquals(Intent.ACTION_SEND, i.action)
    assertEquals("text/markdown", i.type)
    assertEquals(uri, i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
    assertNotEquals(0, i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
}
