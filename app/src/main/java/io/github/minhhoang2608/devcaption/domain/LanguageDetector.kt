package io.github.minhhoang2608.devcaption.domain

enum class Language {
  EN,
  VI,
}

/** Pure heuristic: Vietnamese diacritics or a Vietnamese stop-word majority means VI. */
object LanguageDetector {
  private const val VI_ONLY_CHARS =
    "ăâđêôơưàáảãạằắẳẵặầấẩẫậèéẻẽẹềếểễệìíỉĩịòóỏõọồốổỗộờớởỡợùúủũụừứửữựỳýỷỹỵ"

  private val viOnly = (VI_ONLY_CHARS + VI_ONLY_CHARS.uppercase()).toSet()

  private val stopWords =
    setOf(
      "và",
      "của",
      "là",
      "không",
      "có",
      "được",
      "cho",
      "với",
      "này",
      "các",
      "những",
      "một",
      "trong",
      "đã",
      "thì",
      "khi",
      "bị",
      "lỗi",
      "va",
      "cua",
      "la",
      "khong",
      "co",
      "duoc",
      "voi",
      "nay",
      "cac",
      "nhung",
      "mot",
      "da",
      "thi",
      "bi",
      "loi",
    )

  fun detect(text: String): Language {
    if (text.any { it in viOnly }) return Language.VI
    val words = text.lowercase().split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return Language.EN
    val viCount = words.count { it in stopWords }
    return if (viCount * 2 > words.size) Language.VI else Language.EN
  }
}
