package io.github.minhhoang2608.devcaption.domain

/** User preferences edited in Cài đặt. */
data class AppSettings(
  val defaultModel: String = DEFAULT_MODEL,
  val fallbackModels: List<String> = emptyList(),
  val captionSizeViSp: Int = 20,
  val dailyCap: Int = 1000,
  val offlineOnly: Boolean = false,
  val keepTerms: Boolean = true,
  val speechSource: SpeechSource = SpeechSource.AUTO,
) {
  /** Always derived from the Vietnamese size, so the two can never drift apart. */
  val captionSizeEnSp: Int
    get() = enCaptionSizeFor(captionSizeViSp)

  companion object {
    const val DEFAULT_MODEL = "meta-llama/llama-3.3-70b-instruct:free"
    val CAPTION_SIZE_RANGE = 16..32
  }
}

/** English caption size: 70% of the Vietnamese size, rounded half up (16→11, 20→14, 32→22). */
fun enCaptionSizeFor(viSp: Int): Int = (viSp * 7 + 5) / 10
