package io.github.minhhoang2608.devcaption.domain

/** User preferences edited in Cài đặt. */
data class AppSettings(
  /** Ordered chain of OpenRouter model ids: the first is tried first. Never empty. */
  val models: List<String> = listOf(DEFAULT_MODEL),
  val captionSizeViSp: Int = 20,
  val dailyCap: Int = 1000,
  val offlineOnly: Boolean = false,
  /**
   * "Giới hạn 18 lượt/phút": on = the 18 calls per minute limit applies to every model; off = only
   * `:free` models keep it. Absent in storage means on.
   */
  val perMinuteLimit: Boolean = true,
  val keepTerms: Boolean = true,
  val speechSource: SpeechSource = SpeechSource.AUTO,
  /** Engine picked on the Dịch screen for text translation; live captions ignore it. */
  val textEngine: TextEngine = TextEngine.OPENROUTER,
  /** "Hiện thời gian dịch": show each live card's translation time under it. */
  val showLatency: Boolean = false,
  /**
   * The last answer to the system's microphone question was no. False before the first question, so
   * the app asks before it explains.
   */
  val micDenied: Boolean = false,
  /** Consent to send images to the vision AI (OpenRouter); asked once, UNSET until answered. */
  val visionAiConsent: VisionAiConsent = VisionAiConsent.UNSET,
  /**
   * Ordered OpenRouter models that read images: the first is tried first, the others when it fails.
   * 1 to [MAX_VISION_MODELS] distinct ids.
   */
  val visionModels: List<String> = listOf(DEFAULT_VISION_MODEL, DEFAULT_VISION_BACKUP_MODEL),
  /** Saved colour mode; [ThemeMode.AUTO] follows the system. */
  val themeMode: ThemeMode = ThemeMode.AUTO,
) {
  init {
    require(models.isNotEmpty()) { "models must not be empty" }
    require(visionModels.isNotEmpty()) { "visionModels must not be empty" }
    require(visionModels.size <= MAX_VISION_MODELS) { "too many visionModels" }
    require(visionModels.all { it.isNotBlank() }) { "visionModels must not hold blanks" }
    require(visionModels.distinct().size == visionModels.size) { "visionModels must be distinct" }
  }

  /** The first vision model. */
  val visionModel: String
    get() = visionModels.first()

  /** The second vision model, null when the list holds one. */
  val visionBackupModel: String?
    get() = visionModels.getOrNull(1)

  /** Always derived from the Vietnamese size, so the two can never drift apart. */
  val captionSizeEnSp: Int
    get() = enCaptionSizeFor(captionSizeViSp)

  companion object {
    /**
     * First model of a fresh install: it honours thinking off and answered most live cards in under
     * a second in the owner's test (#368). A saved list is never changed.
     */
    const val DEFAULT_MODEL = "nvidia/nemotron-3.5-lightning:free"
    const val DEFAULT_VISION_MODEL = "google/gemma-4-31b-it:free"
    const val DEFAULT_VISION_BACKUP_MODEL = "nvidia/nemotron-3.5-super-vl:free"

    /** Retired default backups (no longer on OpenRouter); only the settings migration reads it. */
    val OLD_VISION_BACKUP_MODELS = setOf("mistralai/mistral-small-3.1-24b-instruct:free")
    const val MAX_VISION_MODELS = 5
    val CAPTION_SIZE_RANGE = 16..32
  }
}

/** Colour mode picked by the user: follow the system, or force light or dark. */
enum class ThemeMode {
  AUTO,
  LIGHT,
  DARK,
}

/** The user's answer to "send images to the vision AI?". */
enum class VisionAiConsent {
  UNSET,
  ALLOWED,
  DENIED,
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
