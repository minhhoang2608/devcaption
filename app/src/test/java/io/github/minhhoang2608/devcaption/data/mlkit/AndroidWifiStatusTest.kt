package io.github.minhhoang2608.devcaption.data.mlkit

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidWifiStatusTest {
  private val context: Context = ApplicationProvider.getApplicationContext()

  private fun setTransport(transport: Int) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = ShadowNetworkCapabilities.newInstance()
    shadowOf(caps).addTransportType(transport)
    shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, caps)
  }

  @Test
  fun wifiTransportIsWifi() {
    setTransport(NetworkCapabilities.TRANSPORT_WIFI)
    assertTrue(AndroidWifiStatus(context).isOnWifi())
  }

  @Test
  fun cellularTransportIsNotWifi() {
    setTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    assertFalse(AndroidWifiStatus(context).isOnWifi())
  }
}
