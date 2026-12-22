package io.github.minhhoang2608.devcaption.ui.translate

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageLaunchHandlerTest {
  private val deleted = mutableListOf<String>()
  private val handler = ImageLaunchHandler { deleted += it }

  @Test
  fun pickCancelled_returnsCancelled() {
    assertEquals(ImageLaunch.Cancelled, handler.onPickResult(null))
    assertEquals(emptyList<String>(), deleted)
  }

  @Test
  fun pickedUri_opens() {
    assertEquals(ImageLaunch.Open("content://x/1"), handler.onPickResult("content://x/1"))
  }

  @Test
  fun captureSuccess_opensTempUri_andKeepsFile() {
    handler.onCaptureStarted("content://p.fileprovider/images/a.jpg")
    assertEquals(
      ImageLaunch.Open("content://p.fileprovider/images/a.jpg"),
      handler.onCaptureResult(true),
    )
    assertEquals(emptyList<String>(), deleted)
  }

  @Test
  fun captureCancelled_deletesTempFile() {
    handler.onCaptureStarted("content://p.fileprovider/images/a.jpg")
    assertEquals(ImageLaunch.Cancelled, handler.onCaptureResult(false))
    assertEquals(listOf("content://p.fileprovider/images/a.jpg"), deleted)
  }

  @Test
  fun secondResultWithoutStart_isCancelledAndDeletesNothing() {
    handler.onCaptureStarted("u")
    handler.onCaptureResult(true)
    assertEquals(ImageLaunch.Cancelled, handler.onCaptureResult(true))
    assertEquals(emptyList<String>(), deleted)
  }

  @Test
  fun restoredHandler_opensSavedCameraUri() {
    handler.onCaptureStarted("content://p.fileprovider/images/a.jpg")
    val saver = ImageLaunchHandler.saver { deleted += it }
    val saved = with(saver) { SaverScopeStub.save(handler) }
    val restored = saver.restore(saved!!)!!
    assertEquals(
      ImageLaunch.Open("content://p.fileprovider/images/a.jpg"),
      restored.onCaptureResult(true),
    )
  }
}

private object SaverScopeStub : androidx.compose.runtime.saveable.SaverScope {
  override fun canBeSaved(value: Any) = true
}
