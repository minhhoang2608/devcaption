package io.github.minhhoang2608.devcaption.domain

/**
 * Ranges of [text] (indices into the original string) where [query] matches, using the same folding
 * as search ([fold]). Non-overlapping, ordered by position; blank query gives none.
 */
fun highlightRanges(text: String, query: String): List<IntRange> {
  val q = query.fold()
  if (q.isBlank()) return emptyList()
  val folded = StringBuilder()
  // For every folded char: start index of its source code point in text.
  val starts = ArrayList<Int>()
  // For every folded char: end index (exclusive) of its source code point, extended by following
  // combining marks that fold to nothing.
  val ends = ArrayList<Int>()
  var i = 0
  while (i < text.length) {
    val cp = text.codePointAt(i)
    val next = i + Character.charCount(cp)
    val f = text.substring(i, next).fold()
    if (f.isEmpty()) {
      if (ends.isNotEmpty()) ends[ends.size - 1] = next
    } else {
      for (c in f) {
        folded.append(c)
        starts.add(i)
        ends.add(next)
      }
    }
    i = next
  }
  val result = ArrayList<IntRange>()
  var from = 0
  val s = folded.toString()
  while (true) {
    val at = s.indexOf(q, from)
    if (at < 0) break
    val last = at + q.length - 1
    val range = starts[at]..(ends[last] - 1)
    result.add(range)
    from = at + q.length
    // Skip matches that would start inside the range just returned (expansions).
    while (from < s.length && starts[from] <= range.last) from++
  }
  return result
}
