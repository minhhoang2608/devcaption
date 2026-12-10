package io.github.minhhoang2608.devcaption.data.mlkit

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

fun interface WifiStatus {
  fun isOnWifi(): Boolean
}

class AndroidWifiStatus(context: Context) : WifiStatus {
  private val connectivity =
    context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  override fun isOnWifi(): Boolean {
    val network = connectivity.activeNetwork ?: return false
    val caps = connectivity.getNetworkCapabilities(network) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
  }
}
