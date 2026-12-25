package io.github.minhhoang2608.devcaption.data.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import io.github.minhhoang2608.devcaption.domain.NotificationPermission

class AndroidNotificationPermission(
  private val context: Context,
  private val sdkInt: Int = Build.VERSION.SDK_INT,
) : NotificationPermission {
  override fun needsRuntimeAsk(): Boolean = sdkInt >= Build.VERSION_CODES.TIRAMISU

  override fun isGranted(): Boolean =
    !needsRuntimeAsk() ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}
