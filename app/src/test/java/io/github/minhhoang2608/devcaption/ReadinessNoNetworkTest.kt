package io.github.minhhoang2608.devcaption

import android.Manifest
import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.minhhoang2608.devcaption.data.audio.AndroidMicPermission
import io.github.minhhoang2608.devcaption.data.fake.FakeReadinessChecker
import io.github.minhhoang2608.devcaption.data.settings.secureKeysDataStore
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ReadinessReason
import io.github.minhhoang2608.devcaption.domain.RealReadinessChecker
import io.github.minhhoang2608.devcaption.domain.SpeechSource
import io.github.minhhoang2608.devcaption.ui.live.textRes
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The readiness rows of the normal container: real readers, every HTTP call sent to a mock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReadinessNoNetworkTest {
  private val app: Application = ApplicationProvider.getApplicationContext()

  /** Sends every request to [server], whatever its host is. */
  private fun redirectedClient(server: MockWebServer): OkHttpClient {
    val target = server.url("/")
    return OkHttpClient.Builder()
      .addInterceptor { chain ->
        val url =
          chain
            .request()
            .url
            .newBuilder()
            .scheme(target.scheme)
            .host(target.host)
            .port(target.port)
            .build()
        chain.proceed(chain.request().newBuilder().url(url).build())
      }
      .build()
  }

  /** Marks a key as saved without a real one: the presence check never decrypts it. */
  private suspend fun markSaved(service: KeyService, saved: Boolean) {
    val entry = stringPreferencesKey("key_${service.name.lowercase()}_ct")
    app.secureKeysDataStore.edit { if (saved) it[entry] = "placeholder" else it.remove(entry) }
  }

  @Test
  fun collectingTheRowsSendsNoRequest() = runBlocking {
    val server = MockWebServer()
    repeat(5) { server.enqueue(MockResponse().setResponseCode(200).setBody("{}")) }
    server.start()
    val client = redirectedClient(server)
    val c =
      AppContainer(
        app,
        isE2E = false,
        httpClientFactory = { client },
        openRouterClientFactory = { client },
      )
    try {
      assertTrue(c.readinessChecker is RealReadinessChecker)
      c.readinessChecker.rows.test {
        assertEquals(listOf(false, false, false), awaitItem().map { it.ready })
        KeyService.entries.forEach { markSaved(it, true) }
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        c.readinessChecker.refresh()
        assertEquals(listOf(true, true, true), awaitItem().map { it.ready })
        c.settingsRepository.setSpeechSource(SpeechSource.SONIOX)
        assertEquals(KeyService.SONIOX, awaitItem()[1].service)
      }
      assertEquals(0, server.requestCount)
    } finally {
      KeyService.entries.forEach { markSaved(it, false) }
      c.settingsRepository.setSpeechSource(SpeechSource.AUTO)
      c.database.close()
      server.shutdown()
    }
  }

  @Test
  fun e2eContainerUsesTheFake() {
    val c = AppContainer(app, isE2E = true)
    assertTrue(c.readinessChecker is FakeReadinessChecker)
  }

  @Test
  fun micPermissionFollowsTheSystem() {
    val permission = AndroidMicPermission(app)
    assertFalse(permission.isGranted())
    shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
    assertTrue(permission.isGranted())
  }

  @Test
  fun reasonsAreShortVietnameseTexts() {
    assertEquals(
      listOf("Cần quyền micro", "Chưa có key", "Đã hết lượt dịch hôm nay", "Hết credit"),
      ReadinessReason.entries.map { app.getString(it.textRes) },
    )
  }
}
