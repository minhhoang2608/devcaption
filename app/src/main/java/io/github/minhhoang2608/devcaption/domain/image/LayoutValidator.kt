package io.github.minhhoang2608.devcaption.domain.image

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Makes an AI answer safe: only known types and real line numbers, each line used once (first use
 * wins), left-out lines become paragraphs. Text always comes from the recognised lines.
 */
object LayoutValidator {
  const val ME = "Tôi"
  private const val ANONYMOUS_PREFIX = "Người "

  fun validate(raw: JsonArray, lines: List<RecognizedLine>): List<ImageBlock> {
    val byIndex = lines.associateBy { it.index }
    val used = HashSet<Int>()
    val keys = HashMap<ImageBlock, String?>() // identity of each message block -> sender key
    val result = ArrayList<ImageBlock>()

    for (element in raw) {
      val obj = element as? JsonObject ?: continue
      val type = typeOf(obj.str("type")) ?: continue
      val content = takeLines(obj["lines"], byIndex, used).sortedBy { it.index }
      if (content.isEmpty()) continue
      result += buildBlock(type, obj, content, byIndex, used, keys)
    }
    return insertLeftOut(nameSenders(result, keys), lines, used)
  }

  private fun buildBlock(
    type: BlockType,
    obj: JsonObject,
    content: List<RecognizedLine>,
    byIndex: Map<Int, RecognizedLine>,
    used: MutableSet<Int>,
    keys: MutableMap<ImageBlock, String?>,
  ): ImageBlock =
    when (type) {
      BlockType.HEADING -> ImageBlock(content, type, level = (obj.int("level") ?: 1).coerceIn(1, 3))
      BlockType.LIST_ITEM -> {
        val marker = obj.str("marker")?.takeIf { it.isNotEmpty() && content[0].text.startsWith(it) }
        ImageBlock(content, type, marker = marker)
      }
      BlockType.TABLE_CELL -> {
        val table = obj.int("table")
        val row = obj.int("row")
        val col = obj.int("col")
        if (table == null || row == null || col == null) ImageBlock(content)
        else ImageBlock(content, type, cell = TableCell(table, row, col))
      }
      BlockType.MESSAGE -> {
        val senderLine = takeLine(obj["sender_line"], byIndex, used)
        val timeLine = takeLine(obj["time_line"], byIndex, used)
        val side =
          if (obj.str("side")?.lowercase() == "right") MessageSide.RIGHT else MessageSide.LEFT
        val key =
          obj.str("sender")?.takeIf { it.isNotBlank() }
            ?: senderLine?.text?.takeIf { it.isNotBlank() }
        ImageBlock(content, type, message = MessageInfo(side, "", senderLine, timeLine)).also {
          keys[it] = key
        }
      }
      else -> ImageBlock(content, type)
    }

  /**
   * One name per sender key: the first sender line text seen for that key, else "Tôi" for a
   * right-side message, else "Người A", "Người B"… (only left-side keys take letters).
   */
  private fun nameSenders(
    blocks: List<ImageBlock>,
    keys: Map<ImageBlock, String?>,
  ): List<ImageBlock> {
    val given = HashMap<String?, String>()
    for (b in blocks) {
      val m = b.message ?: continue
      val text = m.senderLine?.text?.takeIf { it.isNotBlank() }
      if (text != null) given.putIfAbsent(keys[b], text)
    }
    val anonymous = HashMap<String?, String>()
    return blocks.map { b ->
      val m = b.message ?: return@map b
      val key = keys[b]
      val name =
        given[key]
          ?: if (m.side == MessageSide.RIGHT) ME
          else anonymous.getOrPut(key) { ANONYMOUS_PREFIX + ('A' + anonymous.size) }
      b.copy(message = m.copy(sender = name))
    }
  }

  private fun insertLeftOut(
    blocks: List<ImageBlock>,
    lines: List<RecognizedLine>,
    used: Set<Int>,
  ): List<ImageBlock> {
    val missing = lines.filter { it.index !in used }.distinctBy { it.index }
    if (missing.isEmpty()) return blocks
    val out = ArrayList(blocks)
    for (line in missing.sortedBy { it.index }) {
      // After the block whose highest line index is the nearest below this line.
      var at = 0
      var best = Int.MIN_VALUE
      out.forEachIndexed { i, b ->
        val top = b.allLines().maxOf { it.index }
        if (top < line.index && top >= best) {
          best = top
          at = i + 1
        }
      }
      out.add(at, ImageBlock(listOf(line)))
    }
    return out
  }

  private fun ImageBlock.allLines(): List<RecognizedLine> =
    lines + listOfNotNull(message?.senderLine, message?.timeLine)

  private fun takeLines(
    el: JsonElement?,
    byIndex: Map<Int, RecognizedLine>,
    used: MutableSet<Int>,
  ): List<RecognizedLine> = (el as? JsonArray).orEmpty().mapNotNull { takeLine(it, byIndex, used) }

  private fun takeLine(
    el: JsonElement?,
    byIndex: Map<Int, RecognizedLine>,
    used: MutableSet<Int>,
  ): RecognizedLine? {
    val n = el.asInt() ?: return null
    val line = byIndex[n] ?: return null
    return if (used.add(n)) line else null
  }

  private fun typeOf(name: String?): BlockType? =
    BlockType.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }

  private fun JsonElement?.asInt(): Int? {
    val p = this as? JsonPrimitive ?: return null
    return if (p.isString) null else p.contentOrNull?.toIntOrNull()
  }

  private fun JsonObject.int(key: String): Int? = get(key).asInt()

  private fun JsonObject.str(key: String): String? =
    (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
}
