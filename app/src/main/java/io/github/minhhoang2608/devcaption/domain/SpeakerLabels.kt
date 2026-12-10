package io.github.minhhoang2608.devcaption.domain

/** Speaker display names ("Người 1", ...) and palette slots. [format] comes from strings.xml. */
class SpeakerLabels(private val format: String) {
  fun label(speakerIndex: Int): String = String.format(format, speakerIndex + 1)

  companion object {
    const val PALETTE_SIZE = 6

    fun paletteSlot(speakerIndex: Int): Int = Math.floorMod(speakerIndex, PALETTE_SIZE)
  }
}
