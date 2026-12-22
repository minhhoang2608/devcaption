package io.github.minhhoang2608.devcaption.data.fake

/**
 * Scripted image behaviour of the E2E build, chosen by the `e2e_image_scenario` launch argument.
 */
enum class E2eImageScenario {
  /** The image opens and has the fixture text. */
  NORMAL,

  /** The image opens but has no text. */
  EMPTY,

  /** The image cannot be opened. */
  UNOPENABLE,

  /** The AI layout view of a chat screenshot. */
  CHAT,

  /** The AI layout view of a blog page. */
  BLOG;

  companion object {
    fun fromArg(value: String?): E2eImageScenario =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NORMAL
  }
}
