package io.github.minhhoang2608.devcaption.domain

/** User preferences edited in Cài đặt. */
data class AppSettings(
  /** Ordered chain of OpenRouter model ids: the first is tried first. Never empty. */
  val models: List<String> = listOf(DEFAULT_MODEL),
  val captionSizeViSp: Int = 20,
  val dailyCap: Int = 1000,
  val offlineOnly: Boolean = false,
  val keepTerms: Boolean = true,
  val speechSource: SpeechSource = SpeechSource.AUTO,
  /** Engine picked on the Dịch screen for text translation; live captions ignore it. */
  val textEngine: TextEngine = TextEngine.OPENROUTER,
  /** "Hiện thời gian dịch": show each live card's translation time under it. */
  val showLatency: Boolean = false,
) {
  init {
    require(models.isNotEmpty()) { "models must not be empty" }
  }

  /** Always derived from the Vietnamese size, so the two can never drift apart. */
  val captionSizeEnSp: Int
    get() = enCaptionSizeFor(captionSizeViSp)

  companion object {
    const val DEFAULT_MODEL = "meta-llama/llama-3.3-70b-instruct:free"
    val CAPTION_SIZE_RANGE = 16..32
  }
}

/**
 * Engine for text translation (Dịch screen, share, text selection). [OPENROUTER] uses the full
 * fallback chain; [MLKIT] goes straight to ML Kit offline and makes no OpenRouter request.
 */
enum class TextEngine {
  OPENROUTER,
  MLKIT,
}

/** English caption size: 70% of the Vietnamese size, rounded half up (16→11, 20→14, 32→22). */
fun enCaptionSizeFor(viSp: Int): Int = (viSp * 7 + 5) / 10
