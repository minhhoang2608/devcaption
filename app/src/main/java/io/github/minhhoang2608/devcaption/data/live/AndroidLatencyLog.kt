package io.github.minhhoang2608.devcaption.data.live

import android.util.Log
import io.github.minhhoang2608.devcaption.domain.FailedAttempt
import io.github.minhhoang2608.devcaption.domain.LatencyEntry
import io.github.minhhoang2608.devcaption.domain.LatencyLog

/** Writes each live translation timing to logcat: `adb logcat -s DevCaptionLatency`. */
object AndroidLatencyLog : LatencyLog {
  const val TAG = "DevCaptionLatency"

  override fun reply(entry: LatencyEntry) {
    Log.i(TAG, entry.line())
  }

  override fun attemptFailed(attempt: FailedAttempt) {
    Log.i(TAG, attempt.line())
  }
}
