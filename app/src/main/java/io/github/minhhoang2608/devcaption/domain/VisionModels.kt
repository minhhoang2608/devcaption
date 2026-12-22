package io.github.minhhoang2608.devcaption.domain

/** Pure rules for the vision model pair, shared by every [SettingsRepository]. */
object VisionModels {
  /** New (main, backup) after choosing [id] as main, or null when [id] is blank. */
  fun setMain(main: String, backup: String?, id: String): Pair<String, String?>? {
    val n = id.trim()
    if (n.isEmpty()) return null
    return if (n == backup) n to main else n to backup
  }

  /** New backup (null = cleared), or [REJECTED] when [id] equals [main]. */
  fun setBackup(main: String, id: String?): Result {
    val n = id?.trim().orEmpty()
    return when {
      n.isEmpty() -> Result(true, null)
      n == main -> Result(false, null)
      else -> Result(true, n)
    }
  }

  data class Result(val accepted: Boolean, val backup: String?)
}
