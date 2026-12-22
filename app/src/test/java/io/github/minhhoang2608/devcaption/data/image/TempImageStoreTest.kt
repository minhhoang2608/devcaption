package io.github.minhhoang2608.devcaption.data.image

import android.content.ContentResolver
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TempImageStoreTest {
  private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
  private val store = TempImageStore(app)

  // FileProvider caches its path strategy per authority in a static map; every Robolectric test has
  // its own cache dir, so a stale entry would reject paths in other tests.
  private fun resetProviderCache() {
    val f = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
    f.isAccessible = true
    (f.get(null) as MutableMap<*, *>).clear()
  }

  @Before fun before() = resetProviderCache()

  @After fun after() = resetProviderCache()

  @Test
  fun createsFileInCacheImagesWithFileProviderUri() {
    val t = store.create()
    assertEquals(java.io.File(app.cacheDir, "images"), t.file.parentFile)
    assertEquals(ContentResolver.SCHEME_CONTENT, t.uri.scheme)
    assertEquals("${app.packageName}.fileprovider", t.uri.authority)
  }

  @Test
  fun deleteRemovesFileAndMissingFileDoesNotThrow() {
    val t = store.create()
    t.file.writeText("x")
    assertTrue(store.delete(t.file))
    assertFalse(t.file.exists())
    assertFalse(store.delete(t.file))
  }

  @Test
  fun clearEmptiesFolder() {
    val a = store.create().file.also { it.writeText("a") }
    val b = store.create().file.also { it.writeText("b") }
    store.clear()
    assertFalse(a.exists())
    assertFalse(b.exists())
  }

  @Test
  fun deleteByUri_deletesOurFile() {
    val t = store.create()
    t.file.writeText("x")
    assertTrue(store.deleteByUri(t.uri.toString()))
    assertFalse(t.file.exists())
  }

  @Test
  fun deleteByUri_ignoresForeignUris() {
    val t = store.create()
    t.file.writeText("x")
    assertFalse(store.deleteByUri("content://other.provider/images/${t.file.name}"))
    assertFalse(store.deleteByUri("content://${app.packageName}.fileprovider/exports/a.jpg"))
    assertFalse(store.deleteByUri("content://${app.packageName}.fileprovider/images/../a"))
    assertFalse(store.deleteByUri("file:///etc/passwd"))
    assertTrue(t.file.exists())
  }
}
