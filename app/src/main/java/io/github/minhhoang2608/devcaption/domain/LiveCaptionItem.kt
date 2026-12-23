package io.github.minhhoang2608.devcaption.domain

/** One row of the live caption list: a caption card or a placeholder for hidden captions. */
sealed interface LiveCaptionItem {
  /** Stable while the row grows, so a list can animate and keep its scroll position. */
  val key: String

  data class Card(val caption: Caption) : LiveCaptionItem {
    override val key: String = "c${caption.id}"
  }

  /**
   * A run of consecutive captions of one speaker on one connection that a "Đây là tôi" mark hides.
   * [speakerIndex] and [connection] tell which mark to remove to show them again.
   */
  data class Hidden(val speakerIndex: Int, val connection: Int, val firstCaptionId: Long) :
    LiveCaptionItem {
    override val key: String = "h$firstCaptionId"
  }
}

/**
 * Builds the list rows from [all]: visible captions become cards, and consecutive hidden finals of
 * the same speaker and connection collapse into one placeholder. A hidden interim line yields
 * nothing. Another speaker in between starts a new placeholder.
 */
fun captionItems(
  all: List<Caption>,
  connectionOf: (Caption) -> Int,
  isHidden: (Caption) -> Boolean,
): List<LiveCaptionItem> {
  val items = ArrayList<LiveCaptionItem>()
  for (caption in all) {
    if (!isHidden(caption)) {
      items += LiveCaptionItem.Card(caption)
      continue
    }
    if (caption.isInterim) continue
    val connection = connectionOf(caption)
    val last = items.lastOrNull()
    if (
      last is LiveCaptionItem.Hidden &&
        last.speakerIndex == caption.speakerIndex &&
        last.connection == connection
    ) {
      continue
    }
    items += LiveCaptionItem.Hidden(caption.speakerIndex, connection, caption.id)
  }
  return items
}
