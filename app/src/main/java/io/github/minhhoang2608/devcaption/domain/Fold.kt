package io.github.minhhoang2608.devcaption.domain

import java.text.Normalizer
import java.util.Locale

private val combiningMarks = Regex("\\p{Mn}+")

/**
 * Diacritic-free, case-insensitive form used for glossary matching: "TRIỂN KHAI" -> "trien khai".
 * The only place that decides diacritic-free matching.
 */
fun String.fold(): String {
  val mapped = replace('đ', 'd').replace('Đ', 'D')
  return Normalizer.normalize(mapped, Normalizer.Form.NFD)
    .replace(combiningMarks, "")
    .lowercase(Locale.ROOT)
}
