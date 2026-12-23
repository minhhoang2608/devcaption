package io.github.minhhoang2608.devcaption.ui.history

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.minhhoang2608.devcaption.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object SessionFormat {
  private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

  fun startTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    hhmm.format(Instant.ofEpochMilli(millis).atZone(zone))

  /** Under one minute shows seconds, otherwise whole minutes (floored). */
  fun duration(seconds: Int): DurationText {
    val s = seconds.coerceAtLeast(0)
    return if (s < 60) DurationText(R.string.session_duration_seconds, s)
    else DurationText(R.string.session_duration, s / 60)
  }

  @Composable
  fun durationText(seconds: Int): String {
    val d = duration(seconds)
    return stringResource(d.res, d.value)
  }
}

data class DurationText(@StringRes val res: Int, val value: Int)
