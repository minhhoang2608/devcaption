package io.github.minhhoang2608.devcaption.ui.settings

import android.content.res.Resources
import androidx.annotation.StringRes
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.AppVersionInfo
import io.github.minhhoang2608.devcaption.domain.KeyStatus
import io.github.minhhoang2608.devcaption.domain.ModelRole

@get:StringRes
val KeyStatus.labelRes: Int
  get() =
    when (this) {
      KeyStatus.VALID -> R.string.key_valid
      KeyStatus.MISSING -> R.string.key_status_missing
      KeyStatus.INVALID -> R.string.key_status_invalid
      KeyStatus.UNCHECKED -> R.string.key_status_unchecked
    }

@get:StringRes
val ModelRole.labelRes: Int
  get() =
    when (this) {
      ModelRole.ACTIVE -> R.string.model_role_active
      ModelRole.BACKUP -> R.string.model_role_backup
    }

/**
 * The line at the bottom of Cài đặt, "DevCaption 1.0.0-rc.7 (8) · 5cbc5f9", without the commit when
 * unknown.
 */
fun appVersionLine(resources: Resources, info: AppVersionInfo): String {
  val base =
    resources.getString(
      R.string.settings_version_line,
      resources.getString(R.string.app_name),
      info.versionName,
      info.versionCode,
    )
  val commit = info.commit.trim()
  return if (commit.isEmpty()) base
  else resources.getString(R.string.settings_version_line_commit, base, commit)
}
