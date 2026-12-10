package io.github.minhhoang2608.devcaption.domain

/** Pure operations on the ordered model list, shared by every [SettingsRepository]. */
object ModelList {
  fun normalize(models: List<String>): List<String> =
    models.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

  fun add(models: List<String>, id: String): List<String> {
    val clean = id.trim()
    return if (clean.isEmpty() || clean in models) models else models + clean
  }

  /** Null when [id] is unknown or the last model. */
  fun remove(models: List<String>, id: String): List<String>? =
    if (id !in models || models.size <= 1) null else models - id

  /** Null when [id] is unknown or already at the requested end. */
  fun move(models: List<String>, id: String, up: Boolean): List<String>? {
    val i = models.indexOf(id)
    val j = if (up) i - 1 else i + 1
    if (i < 0 || j !in models.indices) return null
    return models.toMutableList().also { java.util.Collections.swap(it, i, j) }
  }
}
