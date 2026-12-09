package io.github.minhhoang2608.devcaption.domain

/**
 * Typed failure of a translation. Plain Kotlin, no Android imports. No type holds free text, a
 * response body or an API key, and [cause] is never set, so [toString] is safe to log.
 */
sealed class TranslateError(val code: String) : Exception(code) {
  data object RateLimited : TranslateError("rate_limited")

  data object NoCredit : TranslateError("no_credit")

  data object InvalidKey : TranslateError("invalid_key")

  data object Timeout : TranslateError("timeout")

  data object EmptyResponse : TranslateError("empty_response")

  data object OfflinePackMissing : TranslateError("offline_model_missing")

  data object NetworkUnavailable : TranslateError("network_unavailable")

  data class ServerError(val httpCode: Int) : TranslateError("server_error")

  data class PlaceholderMismatch(val error: PlaceholderError, val index: Int?) :
    TranslateError("placeholder_mismatch")

  override fun toString(): String =
    when (this) {
      is ServerError -> "TranslateError.ServerError(httpCode=$httpCode)"
      is PlaceholderMismatch -> "TranslateError.PlaceholderMismatch(${error.code}, index=$index)"
      else -> "TranslateError.${this::class.simpleName}"
    }
}
