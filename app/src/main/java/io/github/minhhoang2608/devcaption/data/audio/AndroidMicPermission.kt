package io.github.minhhoang2608.devcaption.data.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import io.github.minhhoang2608.devcaption.domain.MicPermission

class AndroidMicPermission(private val context: Context) : MicPermission {
  override fun isGranted(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED
}
