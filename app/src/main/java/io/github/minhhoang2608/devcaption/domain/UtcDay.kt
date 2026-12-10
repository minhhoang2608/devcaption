package io.github.minhhoang2608.devcaption.domain

import java.time.Instant
import java.time.ZoneOffset

/** The UTC date of [now] as `yyyy-MM-dd`. Never uses the system time zone. */
fun utcDate(now: Instant): String = now.atOffset(ZoneOffset.UTC).toLocalDate().toString()

/** Calls left under [cap]; never negative. */
fun remainingCalls(cap: Int, calls: Int): Int = maxOf(0, cap - calls)
