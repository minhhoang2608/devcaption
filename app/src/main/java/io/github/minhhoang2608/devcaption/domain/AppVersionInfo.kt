package io.github.minhhoang2608.devcaption.domain

/** Version of the installed build. */
interface AppVersionInfo {
  val versionName: String
  val versionCode: Long

  /** Short build commit; empty when unknown. */
  val commit: String
}
