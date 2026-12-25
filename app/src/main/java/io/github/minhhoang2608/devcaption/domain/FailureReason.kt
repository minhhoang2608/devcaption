package io.github.minhhoang2608.devcaption.domain

/** Fixed reason codes for a failed online caption attempt. Never a body, text or key. */
enum class FailureReason(val code: String) {
  NotAllowed("not_allowed"),
  NoCredit("no_credit"),
  RateLimited("rate_limited"),
  BadRequest("bad_request"),
  Timeout("timeout"),
  Server("server"),
  Other("other");

  companion object {
    fun classify(status: Int?, timeout: Boolean): FailureReason =
      when {
        timeout -> Timeout
        status == 403 -> NotAllowed
        status == 402 -> NoCredit
        status == 429 -> RateLimited
        status == 400 -> BadRequest
        status != null && status in 500..599 -> Server
        else -> Other
      }
  }
}

/** The HTTP status a typed failure stands for, or null when there is none. */
fun httpStatusOf(e: Throwable): Int? =
  when (e) {
    is RateLimited -> 429
    is NoCredit -> 402
    is InvalidKey -> 401
    is ModelNotFound -> e.code
    is ServerError -> e.code.takeIf { it != 0 }
    else -> null
  }
