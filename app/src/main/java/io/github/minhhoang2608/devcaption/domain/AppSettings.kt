package io.github.minhhoang2608.devcaption.domain

/** User preferences edited in Cài đặt. */
data class AppSettings(
  val defaultModel: String = DEFAULT_MODEL,
  val fallbackModels: List<String> = emptyList(),
  val captionSizeViSp: Int = 20,
  val captionSizeEnSp: Int = 14,
  val dailyCap: Int = 1000,
  val offlineOnly: Boolean = false,
  val keepTerms: Boolean = true,
) {
  companion object {
    const val DEFAULT_MODEL = "meta-llama/llama-3.3-70b-instruct:free"
    val CAPTION_SIZE_RANGE = 16..32
  }
}
