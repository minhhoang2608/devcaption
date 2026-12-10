package io.github.minhhoang2608.devcaption.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import io.github.minhhoang2608.devcaption.domain.LiveServiceLauncher

class AndroidLiveServiceLauncher(private val context: Context) : LiveServiceLauncher {
  override fun startService() {
    ContextCompat.startForegroundService(context, Intent(context, LiveCaptionService::class.java))
  }

  override fun stopService() {
    context.stopService(Intent(context, LiveCaptionService::class.java))
  }
}
