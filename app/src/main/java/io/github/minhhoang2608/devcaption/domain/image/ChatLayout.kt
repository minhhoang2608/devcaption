package io.github.minhhoang2608.devcaption.domain.image

/**
 * Turns a [ChatDetection] into message blocks when the image looks like a chat (docs/tech-stack.md
 * § 6, rules 5-7). Pure Kotlin. Lines that are not in a message stay paragraph or code blocks.
 */
internal object ChatLayout {
  /** The tallest line may be at most this many times the shortest one (rejects big headings). */
  private const val MAX_HEIGHT_RATIO = 1.6

  private const val MIN_PER_SIDE = 2
  private const val MIN_SIDE_CHANGES = 2
  private const val MIN_HEADERS = 2

  /** Sender of an unnamed message on the left when no earlier name exists. */
  const val LEFT_DEFAULT = "Người A"

  /** Sender of an unnamed message on the right when no earlier name exists. */
  const val RIGHT_DEFAULT = LayoutValidator.ME

  /**
   * Blocks in reading order, or null when [ordered] (numbered, in reading order) is not a chat.
   * Every line appears exactly once, except ignored avatar initials.
   */
  fun build(ordered: List<RecognizedLine>, detection: ChatDetection): List<ImageBlock>? {
    val messages = usable(detection.messages, ordered)
    val ignored = detection.ignored.map { it.index }.toSet()
    val taken = messages.flatMap { indexes(it, ordered) }.toSet() + ignored
    val leftovers = ordered.filter { it.index !in taken }
    if (!isChat(messages, leftovers, ordered)) return null

    val senders = senders(messages)
    val byFirst = messages.associateBy { indexes(it, ordered).min() }
    val stats = SimpleLayout.Stats.of(ordered)

    val blocks = mutableListOf<ImageBlock>()
    var run = mutableListOf<RecognizedLine>()

    fun flush() {
      if (run.isNotEmpty()) blocks += SimpleLayout.paragraphs(run, stats)
      run = mutableListOf()
    }

    for (line in ordered) {
      val m = byFirst[line.index]
      when {
        m != null -> {
          flush()
          blocks += messageBlock(m, senders.getValue(m), ordered)
        }
        line.index in taken -> Unit
        else -> run += line
      }
    }
    flush()
    return blocks
  }

  /** Rule 5. Messages are already filtered by [usable]. */
  private fun isChat(
    messages: List<ChatMessage>,
    leftovers: List<RecognizedLine>,
    ordered: List<RecognizedLine>,
  ): Boolean {
    val headers = messages.mapNotNull { it.header }
    if (headers.size >= MIN_HEADERS && headers.any { it.name != null }) return true

    val left = messages.count { it.side == MessageSide.LEFT }
    val right = messages.count { it.side == MessageSide.RIGHT }
    if (left < MIN_PER_SIDE || right < MIN_PER_SIDE) return false
    val changes = messages.zipWithNext().count { (a, b) -> a.side != b.side }
    if (changes < MIN_SIDE_CHANGES) return false
    if (rows(leftovers) > messages.size) return false
    val heights = ordered.map { it.box.height }
    return heights.max() <= MAX_HEIGHT_RATIO * heights.min().coerceAtLeast(1)
  }

  /** Messages in reading order without the ones that cannot be shown as bubbles (rule 6). */
  private fun usable(all: List<ChatMessage>, ordered: List<RecognizedLine>): List<ChatMessage> {
    val withBody = all.filter { it.body.isNotEmpty() }.sortedBy { indexes(it, ordered).min() }
    val firstHeader = withBody.indexOfFirst { it.header != null }
    return if (firstHeader < 0) withBody else withBody.drop(firstHeader)
  }

  private fun rows(lines: List<RecognizedLine>): Int {
    var count = 0
    var prev: RecognizedLine? = null
    for (l in lines) {
      if (prev == null || !SimpleLayout.sameRowCentres(prev.box, l.box)) count++
      prev = l
    }
    return count
  }

  private fun senders(messages: List<ChatMessage>): Map<ChatMessage, String> {
    val lastNamed = HashMap<MessageSide, String>()
    val result = LinkedHashMap<ChatMessage, String>()
    for (m in messages) {
      val name = m.header?.name
      if (name != null) lastNamed[m.side] = name
      result[m] =
        lastNamed[m.side] ?: if (m.side == MessageSide.LEFT) LEFT_DEFAULT else RIGHT_DEFAULT
    }
    return result
  }

  private fun messageBlock(
    m: ChatMessage,
    sender: String,
    ordered: List<RecognizedLine>,
  ): ImageBlock {
    val header = m.header
    val nameLine = header?.nameLine?.let { ordered[it] }
    val timeLine = header?.let { ordered[it.timeLine] }
    val info =
      if (
        header != null && nameLine != null && timeLine != null && nameLine.index == timeLine.index
      ) {
        // Name and time share one OCR line: the bubble shows only the time.
        MessageInfo(m.side, sender, nameLine, timeLine.copy(text = header.time))
      } else {
        MessageInfo(m.side, sender, nameLine, timeLine)
      }
    return ImageBlock(m.body, BlockType.MESSAGE, message = info)
  }

  /** Indexes of every line of [m]: header lines and body, positions resolved through [ordered]. */
  private fun indexes(m: ChatMessage, ordered: List<RecognizedLine>): List<Int> {
    val h = m.header
    val head = listOfNotNull(h?.nameLine, h?.timeLine).map { ordered[it].index }
    return head + m.body.map { it.index }
  }
}
