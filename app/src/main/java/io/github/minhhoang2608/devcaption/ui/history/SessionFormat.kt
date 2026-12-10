package io.github.minhhoang2608.devcaption.ui.history

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object SessionFormat {
  private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

  fun startTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    hhmm.format(Instant.ofEpochMilli(millis).atZone(zone))

  fun durationMinutes(seconds: Int): Int = seconds / 60
}
