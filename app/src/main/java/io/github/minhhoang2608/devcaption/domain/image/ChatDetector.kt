package io.github.minhhoang2608.devcaption.domain.image

import kotlin.math.max

/** The name and time line(s) above a chat message. Indexes point into the detector input. */
data class ChatHeader(val name: String?, val time: String, val nameLine: Int?, val timeLine: Int)

/** One candidate chat message: an optional [header], its [body] lines and the [side] it sits on. */
data class ChatMessage(
  val side: MessageSide,
  val header: ChatHeader?,
  val body: List<RecognizedLine>,
)

/** Candidate messages plus the lines that are not part of any message, in input order. */
data class ChatDetection(
  val messages: List<ChatMessage>,
  val leftovers: List<RecognizedLine>,
  /** Avatar initials between a header row and its body: not text of the picture. */
  val ignored: List<RecognizedLine> = emptyList(),
)

/**
 * Finds chat message headers, messages and sides from text positions only (docs/tech-stack.md § 6).
 * Pure Kotlin. Deciding whether an image is a chat and naming senders is [ChatLayout].
 */
object ChatDetector {
  /** A name and its time are one header when they are less than this many line heights apart. */
  const val HEADER_GAP_H = 3.0

  /** A gap smaller than this many line heights keeps lines in one message. */
  const val MESSAGE_GAP_H = 0.8

  /**
   * The gap from a header row (name and time) to the first body line may be this many line heights.
   * Header rows have no descenders, so their boxes are short and the gap measured from the box
   * bottom is larger than between body lines.
   */
  const val HEADER_BODY_GAP_H = 1.2

  /** Left edges of lines in one message may differ by this many line heights. */
  const val MESSAGE_ALIGN_H = 1.0

  /** Left side: left offset up to this share of the message-area width. */
  const val LEFT_MAX = 0.10

  /** Right side: left offset above this share of the width... */
  const val RIGHT_MIN_LEFT = 0.15

  /** ...and right offset at most this share... */
  const val RIGHT_MAX_RIGHT = 0.25

  /** ...and left offset exceeds right offset by at least this share. */
  const val RIGHT_MARGIN_DIFF = 0.10

  const val MAX_NAME_WORDS = 4
  const val AVATAR_MAX_CHARS = 2

  /** Rows with at least this many lines are multi-column (status bars, tables). */
  private const val MULTI_COLUMN = 2

  private val TIME = Regex("(?<![\\d:])(?:[01]?\\d|2[0-3]):[0-5]\\d(?:\\s?[AaPp][Mm])?$")
  private val AVATAR = Regex("^[A-Z]{1,$AVATAR_MAX_CHARS}$")

  private class Draft(var header: ChatHeader?, var headerBox: TextBox?) {
    val body = mutableListOf<Int>()
  }

  /** [lines] must already be in reading order (top to bottom, left to right in a row). */
  fun detect(lines: List<RecognizedLine>): ChatDetection {
    if (lines.isEmpty()) return ChatDetection(emptyList(), emptyList())
    val h = SimpleLayout.median(lines.map { it.box.height }).toDouble()
    val used = mutableSetOf<Int>()

    // 1-2. Rows, then drop avatar initials that start a row with other text.
    val rows = mutableListOf<MutableList<Int>>()
    for (i in lines.indices) {
      val row = rows.lastOrNull()
      if (row != null && SimpleLayout.sameRowCentres(lines[row.first()].box, lines[i].box)) {
        row += i
      } else {
        rows += mutableListOf(i)
      }
    }
    val ignoredIdx = mutableSetOf<Int>()
    for (r in rows.indices) {
      if (isStandaloneAvatar(lines, rows, r)) ignoredIdx += rows[r].single()
    }
    val active =
      rows
        .filter { row -> row.size != 1 || row.single() !in ignoredIdx }
        .map { row ->
          if (row.size > 1 && AVATAR.matches(lines[row.first()].text.trim())) row.drop(1) else row
        }
        .filter { it.isNotEmpty() }
    val activeLines = active.flatten()

    // 3. Message area.
    // Anchored on the rows that end in a time (headers) so a channel title or a lone line left of
    // the messages does not shift the area; without such rows, on all lines.
    val timeRowLines = active.filter { TIME.find(lines[it.last()].text.trim()) != null }.flatten()
    val areaLeft0 = (timeRowLines.ifEmpty { activeLines }).minOf { lines[it].box.left }
    val areaRight = activeLines.maxOf { lines[it].box.right }
    fun side(box: TextBox, areaLeft: Int): MessageSide? {
      val w = max(1, areaRight - areaLeft).toDouble()
      val l = (box.left - areaLeft) / w
      val r = (areaRight - box.right) / w
      return when {
        l <= LEFT_MAX -> MessageSide.LEFT
        l > RIGHT_MIN_LEFT && r <= RIGHT_MAX_RIGHT && l - r >= RIGHT_MARGIN_DIFF ->
          MessageSide.RIGHT
        else -> null
      }
    }

    // 4. Header rows.
    val headers = HashMap<Int, ChatHeader>() // row position -> header
    val headerBoxes = HashMap<Int, TextBox>()
    val stackedNames = mutableSetOf<Int>() // row positions of names stacked above a time line
    for ((r, row) in active.withIndex()) {
      val last = lines[row.last()]
      val m = TIME.find(last.text.trim()) ?: continue
      val time = m.value
      val before = last.text.trim().substring(0, m.range.first).trim()
      var stacked: List<Int>? = null
      val header =
        when {
          before.isNotEmpty() ->
            if (row.size == 1 && wordCount(before) <= MAX_NAME_WORDS)
              ChatHeader(before, time, row.last(), row.last())
            else null
          row.size == 1 -> {
            val nameRow = stackedNameRow(lines, active, headers, r, h)
            if (nameRow != null) {
              stacked = nameRow
              ChatHeader(lines[nameRow.single()].text.trim(), time, nameRow.single(), row.last())
            } else {
              ChatHeader(null, time, null, row.last())
            }
          }
          row.size == 2 -> {
            val nameLine = lines[row.first()]
            val gap = last.box.left - nameLine.box.right
            if (gap < HEADER_GAP_H * h && wordCount(nameLine.text) <= MAX_NAME_WORDS)
              ChatHeader(nameLine.text.trim(), time, row.first(), row.last())
            else null
          }
          else -> null
        } ?: continue
      val box = union((stacked.orEmpty() + row).map { lines[it].box })
      if (side(box, areaLeft0) == null) continue // centred: a date divider
      if (stacked != null) stackedNames += r - 1
      headers[r] = header
      headerBoxes[r] = box
    }

    // 5. Left margin from bodies directly under at least two headers.
    val under =
      headers.keys.mapNotNull { r ->
        val next = active.getOrNull(r + 1) ?: return@mapNotNull null
        if (r + 1 in headers || next.size != 1) return@mapNotNull null
        val body = lines[next.first()]
        val gap = body.box.top - headerBoxes.getValue(r).bottom
        if (gap < HEADER_BODY_GAP_H * h && !SimpleLayout.isCode(body.text)) body.box.left else null
      }
    val margin = if (under.size >= 2) under.min() else areaLeft0

    // 6. Walk rows into drafts.
    val drafts = mutableListOf<Draft>()
    var cur: Draft? = null
    for ((r, row) in active.withIndex()) {
      if (r in stackedNames) continue
      val header = headers[r]
      if (header != null) {
        cur = Draft(header, headerBoxes.getValue(r)).also { drafts += it }
        continue
      }
      if (row.size >= MULTI_COLUMN) {
        cur = null
        continue
      }
      val i = row.single()
      val l = lines[i]
      if (SimpleLayout.isCode(l.text)) {
        cur = null
        continue
      }
      val c = cur
      val prev = c?.body?.lastOrNull()?.let { lines[it].box } ?: c?.headerBox
      val maxGap = if (c != null && c.body.isEmpty()) HEADER_BODY_GAP_H else MESSAGE_GAP_H
      val joins =
        c != null &&
          prev != null &&
          l.box.top - prev.bottom < maxGap * h &&
          Math.abs(l.box.left - prev.left) <= MESSAGE_ALIGN_H * h
      if (joins) {
        c!!.body += i
      } else {
        cur =
          Draft(null, null).also {
            it.body += i
            drafts += it
          }
      }
    }

    // 8. A time-only header nearer to the message above gives it its time.
    val merged = mutableListOf<Draft>()
    for (d in drafts) {
      val hd = d.header
      val above = merged.lastOrNull()
      if (hd != null && hd.name == null && above != null && above.header?.time == null) {
        val aboveBottom =
          (above.body.lastOrNull()?.let { lines[it].box } ?: above.headerBox)?.bottom
        val gapAbove = d.headerBox!!.top - (aboveBottom ?: Int.MIN_VALUE)
        val gapBelow =
          d.body.firstOrNull()?.let { lines[it].box.top - d.headerBox!!.bottom } ?: Int.MAX_VALUE
        if (aboveBottom != null && gapAbove < gapBelow) {
          above.header = hd
          above.headerBox = above.headerBox ?: d.headerBox
          if (d.body.isNotEmpty()) {
            val rest = Draft(null, null)
            rest.body += d.body
            merged += rest
          }
          continue
        }
      }
      merged += d
    }

    // 7. Sides; messages without a side dissolve into leftovers.
    val messages = mutableListOf<ChatMessage>()
    for (d in merged) {
      val boxes = d.body.map { lines[it].box }.ifEmpty { listOfNotNull(d.headerBox) }
      val s = side(union(boxes), margin) ?: continue
      d.header?.let { hd ->
        hd.nameLine?.let { used += it }
        used += hd.timeLine
      }
      used += d.body
      messages += ChatMessage(s, d.header, d.body.map { lines[it] })
    }
    val leftovers = lines.indices.filter { it !in used && it !in ignoredIdx }.map { lines[it] }
    return ChatDetection(messages, leftovers, ignoredIdx.sorted().map { lines[it] })
  }

  /**
   * A one-line row of avatar initials directly between a name/time header row above and a message
   * row below, left of the text of both.
   */
  private fun isStandaloneAvatar(
    lines: List<RecognizedLine>,
    rows: List<List<Int>>,
    r: Int,
  ): Boolean {
    val row = rows[r]
    if (row.size != 1) return false
    val avatar = lines[row.single()]
    if (!AVATAR.matches(avatar.text.trim())) return false
    val prev = rows.getOrNull(r - 1) ?: return false
    val next = rows.getOrNull(r + 1) ?: return false
    if (TIME.find(lines[prev.last()].text.trim()) == null) return false
    val prevBox = union(prev.map { lines[it].box })
    val nextBox = union(next.map { lines[it].box })
    val textLeft = minOf(lines[prev.first()].box.left, lines[next.first()].box.left)
    return avatar.box.right <= textLeft &&
      avatar.box.top >= prevBox.top &&
      avatar.box.bottom <= nextBox.bottom
  }

  /**
   * The row of a short name stacked directly above the time-only row [r], or null. The time must
   * also have a single text line directly under it (a lone time is not a header, so a message above
   * it keeps its time).
   */
  private fun stackedNameRow(
    lines: List<RecognizedLine>,
    active: List<List<Int>>,
    headers: Map<Int, ChatHeader>,
    r: Int,
    h: Double,
  ): List<Int>? {
    val nameRow =
      active.getOrNull(r - 1)?.takeIf { it.size == 1 && (r - 1) !in headers } ?: return null
    val next = active.getOrNull(r + 1)?.takeIf { it.size == 1 } ?: return null
    val name = lines[nameRow.single()]
    val time = lines[active[r].single()]
    val under = lines[next.single()]
    val ok =
      TIME.find(name.text.trim()) == null &&
        wordCount(name.text) <= MAX_NAME_WORDS &&
        !SimpleLayout.isCode(name.text) &&
        time.box.top - name.box.bottom < MESSAGE_GAP_H * h &&
        Math.abs(name.box.left - time.box.left) <= MESSAGE_ALIGN_H * h &&
        under.box.top - time.box.bottom < HEADER_BODY_GAP_H * h &&
        !SimpleLayout.isCode(under.text)
    return if (ok) nameRow else null
  }

  private fun wordCount(s: String) = s.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

  private fun union(boxes: List<TextBox>) =
    TextBox(
      boxes.minOf { it.left },
      boxes.minOf { it.top },
      boxes.maxOf { it.right },
      boxes.maxOf { it.bottom },
    )
}
