package io.github.minhhoang2608.devcaption.data

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import io.github.minhhoang2608.devcaption.BuildConfig
import io.github.minhhoang2608.devcaption.domain.AppVersionInfo

/** Asks the system which version of this package is installed. */
class AndroidAppVersionInfo(context: Context, override val commit: String = BuildConfig.GIT_SHA) :
  AppVersionInfo {
  private val info by lazy { context.packageManager.getPackageInfo(context.packageName, 0) }

  override val versionName: String
    get() = info.versionName.orEmpty()

  override val versionCode: Long
    get() = PackageInfoCompat.getLongVersionCode(info)
}
