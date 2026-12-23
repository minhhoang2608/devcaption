package io.github.minhhoang2608.devcaption

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.fake.FakeEngines
import io.github.minhhoang2608.devcaption.data.fake.FakeTranslateEngine
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.ProtectedTranslateEngine
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The E2E build must never create a network client. Rule: every binding added to [AppContainer]
 * must be touched in [touchAllBindings] so this test keeps covering it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class E2eNoNetworkTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private var httpCalls = 0
  private var openRouterCalls = 0

  private fun container(e2e: Boolean) =
    AppContainer(
      context,
      isE2E = e2e,
      appScope = TestScope(),
      httpClientFactory = {
        httpCalls++
        OkHttpClient()
      },
      openRouterClientFactory = {
        openRouterCalls++
        OkHttpClient()
      },
    )

  private fun touchAllBindings(c: AppContainer): List<Any> {
    val list =
      listOf(
        c.engines,
        c.translateEngine,
        c.usageCounter,
        c.rateLimiter,
        c.glossaryRepository,
        c.historyRepository,
        c.keyStore,
        c.settingsRepository,
        c.keyChecker,
        c.keyCheckHistory,
        c.appVersionInfo,
        c.modelCatalog,
        c.offlinePackManager,
        c.speechEngineFactory(),
        c.liveSessionController,
        c.readinessChecker,
      )
    c.database.close()
    return list
  }

  @Test
  fun e2eContainerBuildsNoHttpClient() {
    touchAllBindings(container(true))
    assertEquals(0, httpCalls)
    assertEquals(0, openRouterCalls)
  }

  @Test
  fun e2eBindsOnlyFakes() {
    val c = container(true)
    val bindings = touchAllBindings(c)
    assertSame(FakeEngines, c.engines)
    assertTrue((c.textTranslationChain as ProtectedTranslateEngine).inner is FakeTranslateEngine)
    val allowed =
      listOf(
        ".data.fake.",
        "FakeEngines",
        "ProtectedTranslateEngine",
        "HistoryRecordingTranslateEngine",
        "RealLiveSessionController",
        "ObservableKeyStore",
      )
    bindings.forEach { b ->
      val name = b.javaClass.name
      assertTrue("$name is not a fake", allowed.any { name.contains(it) })
    }
  }

  @Test
  fun e2eTranslateMakesNoNetworkCall() = runTest {
    val result = container(true).translateEngine.translate("hello", Direction.EN_VI)
    assertEquals("[VI] hello", result.text)
    assertEquals(0, httpCalls)
    assertEquals(0, openRouterCalls)
  }

  @Test
  fun normalContainerUsesFactory() {
    val c = container(false)
    c.keyChecker
    c.modelCatalog
    c.translateEngine
    assertTrue(httpCalls >= 1)
    assertTrue(openRouterCalls >= 1)
  }
}
