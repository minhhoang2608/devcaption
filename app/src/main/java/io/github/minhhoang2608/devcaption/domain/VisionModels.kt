package io.github.minhhoang2608.devcaption.domain

/** Pure rules for the vision model pair, shared by every [SettingsRepository]. */
object VisionModels {
  /** [id] appended, or null when blank, already in [list] or [list] is full. */
  fun add(list: List<String>, id: String): List<String>? {
    val n = id.trim()
    if (n.isEmpty() || n in list || list.size >= AppSettings.MAX_VISION_MODELS) return null
    return list + n
  }

  /** Same result as [setMain] over the whole list: [id] first, a swap when it was the backup. */
  fun setMainIn(list: List<String>, id: String): List<String>? {
    val n = id.trim()
    if (n.isEmpty()) return null
    val i = list.indexOf(n)
    if (i < 0) return listOf(n) + list.drop(1)
    return if (i == 1 && list.size == 2) listOf(n, list[0]) else listOf(n) + (list - n)
  }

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

  /** [list] with the second place set to [id] (null = dropped); null when [id] is the first. */
  fun setBackupIn(list: List<String>, id: String?): List<String>? {
    val r = setBackup(list.first(), id)
    if (!r.accepted) return null
    val rest = list.drop(2).filter { it != r.backup }
    return listOfNotNull(list.first(), r.backup) + rest
  }

  data class Result(val accepted: Boolean, val backup: String?)
}
