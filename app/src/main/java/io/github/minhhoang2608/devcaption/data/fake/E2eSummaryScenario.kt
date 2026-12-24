package io.github.minhhoang2608.devcaption.data.fake

/**
 * Scripted behaviour of the fake session summary in the E2E build, chosen by the
 * `e2e_summary_scenario` launch argument. Fake only: nothing here opens a network connection.
 */
enum class E2eSummaryScenario {
  /** Every summary succeeds with the fixture text. */
  NORMAL,

  /** The first summary fails with "no network"; every later one succeeds. */
  FAIL_ONCE;

  companion object {
    fun fromArg(value: String?): E2eSummaryScenario =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NORMAL
  }
}
