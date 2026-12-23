package io.github.minhhoang2608.devcaption.ui.translate

import androidx.annotation.StringRes
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.EmptyResponse
import io.github.minhhoang2608.devcaption.domain.InvalidKey
import io.github.minhhoang2608.devcaption.domain.NoCredit
import io.github.minhhoang2608.devcaption.domain.RateLimited
import io.github.minhhoang2608.devcaption.domain.ServerError
import io.github.minhhoang2608.devcaption.domain.Timeout
import io.github.minhhoang2608.devcaption.domain.TranslateError

/** What the thin error bar says. Unknown failures use the generic network copy from the design. */
enum class TranslateErrorKind(@StringRes val message: Int) {
  RATE_LIMITED(R.string.translate_error_rate_limited),
  NO_CREDIT(R.string.translate_error_no_credit),
  INVALID_KEY(R.string.translate_error_invalid_key),
  NO_MODEL(R.string.translate_error_no_model_available),
  NETWORK(R.string.translate_error_network),
  PACK_MISSING(R.string.translate_error_pack_missing);

  /** The app went on with the offline engine, so the bar is a notice and not an error. */
  val isFallback: Boolean
    get() = this == RATE_LIMITED

  companion object {
    fun from(error: Throwable): TranslateErrorKind =
      when (error) {
        TranslateError.RateLimited,
        is RateLimited -> RATE_LIMITED
        TranslateError.NoCredit,
        is NoCredit -> NO_CREDIT
        TranslateError.InvalidKey,
        is InvalidKey -> INVALID_KEY
        TranslateError.OfflinePackMissing -> PACK_MISSING
        TranslateError.Timeout,
        TranslateError.NetworkUnavailable,
        is Timeout,
        is ServerError,
        is EmptyResponse -> NETWORK
        else -> NETWORK
      }
  }
}
