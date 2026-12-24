package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val STAMP_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

/** The date and time shown in a session's default name, e.g. `11/12/2026 06:57`. */
fun defaultSessionStamp(startedAtMillis: Long, zone: ZoneId): String =
  STAMP_FORMAT.withZone(zone).format(Instant.ofEpochMilli(startedAtMillis))
