package io.github.minhhoang2608.devcaption

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityShareTest {
  private val app: DevCaptionApp = ApplicationProvider.getApplicationContext()
  private val bus
    get() = app.container.incomingTextBus

  private fun send(text: String?, type: String = "text/plain") =
    Intent(Intent.ACTION_SEND).setType(type).apply { text?.let { putExtra(Intent.EXTRA_TEXT, it) } }

  @Test
  fun manifestResolvesTextShareButNotImages() {
    val pm = app.packageManager
    fun resolves(type: String) =
      pm
        .queryIntentActivities(
          Intent(Intent.ACTION_SEND).setType(type).setPackage(app.packageName),
          PackageManager.MATCH_DEFAULT_ONLY,
        )
        .any { it.activityInfo.name == MainActivity::class.java.name }
    assertTrue(resolves("text/plain"))
    assertFalse(resolves("image/png"))
    val info = pm.getActivityInfo(android.content.ComponentName(app, MainActivity::class.java), 0)
    assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, info.launchMode)
  }

  @Test
  fun shareAtStartPublishesAutoTranslate() {
    Robolectric.buildActivity(MainActivity::class.java, send("The build is flaky on CI.")).create()
    val pending = bus.pending.value
    assertNotNull(pending)
    assertEquals("The build is flaky on CI.", pending!!.text)
    assertTrue(pending.autoTranslate)
  }

  @Test
  fun shareWhileRunningUpdatesPending() {
    val controller = Robolectric.buildActivity(MainActivity::class.java, send("one")).create()
    val first = bus.pending.value!!
    controller.newIntent(send("two"))
    val second = bus.pending.value!!
    assertEquals("two", second.text)
    assertNotEquals(first.id, second.id)
  }

  @Test
  fun shareWithoutTextDoesNothing() {
    val controller = Robolectric.buildActivity(MainActivity::class.java, send(null)).create()
    assertNull(bus.pending.value)
    controller.newIntent(send(null))
    assertNull(bus.pending.value)
  }

  @Test
  fun e2eBridgeIsIgnoredOutsideE2e() {
    assertFalse(app.container.isE2E)
    val intent = Intent(app, MainActivity::class.java).putExtra(MainActivity.E2E_SHARE_TEXT, "x")
    Robolectric.buildActivity(MainActivity::class.java, intent).create()
    assertNull(bus.pending.value)
  }

  @Test
  fun prefillKeysExtraIsIgnoredOutsideE2e() =
    kotlinx.coroutines.test.runTest {
      val intent =
        Intent(app, MainActivity::class.java).putExtra(MainActivity.E2E_PREFILL_KEYS, "true")
      Robolectric.buildActivity(MainActivity::class.java, intent).create()
      assertFalse(
        app.container.keyStore.hasKey(
          io.github.minhhoang2608.devcaption.domain.KeyService.OPENROUTER
        )
      )
    }
}
