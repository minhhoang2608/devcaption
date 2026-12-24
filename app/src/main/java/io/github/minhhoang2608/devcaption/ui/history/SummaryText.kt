package io.github.minhhoang2608.devcaption.ui.history

import androidx.annotation.StringRes
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SummaryFailure

/** The short Vietnamese reason shown when a summary failed; null (unknown) reads as an error. */
@StringRes
fun SummaryFailure?.messageRes(): Int =
  when (this) {
    SummaryFailure.NO_KEY -> R.string.summary_failed_no_key
    SummaryFailure.NO_NETWORK -> R.string.summary_failed_no_network
    SummaryFailure.NO_CALLS_LEFT -> R.string.summary_failed_no_calls
    SummaryFailure.PARTIAL -> R.string.summary_failed_partial
    SummaryFailure.API_ERROR,
    null -> R.string.summary_failed_error
  }
