package io.github.minhhoang2608.devcaption.ui.live

import androidx.annotation.StringRes
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ReadinessReason

/** The short reason shown on a readiness row that is not ready. */
@get:StringRes
val ReadinessReason.textRes: Int
  get() =
    when (this) {
      ReadinessReason.MIC_PERMISSION_MISSING -> R.string.live_ready_mic_missing
      ReadinessReason.KEY_MISSING -> R.string.live_ready_key_missing
      ReadinessReason.DAILY_CAP_REACHED -> R.string.live_ready_daily_cap
      ReadinessReason.OUT_OF_CREDIT -> R.string.live_ready_out_of_credit
    }
