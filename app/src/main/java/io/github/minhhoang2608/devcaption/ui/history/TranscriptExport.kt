package io.github.minhhoang2608.devcaption.ui.history

enum class ExportFormat(val ext: String, val mime: String) {
  Txt("txt", "text/plain"),
  Md("md", "text/markdown"),
}

/** A finished export, ready to be shared as a file. */
data class ExportRequest(val format: ExportFormat, val content: String, val fileName: String)

private const val FALLBACK_NAME = "devcaption-transcript"
private const val MAX_NAME = 60
private val forbidden = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

/** `<sanitised title>.<ext>`; the title is made safe for a file name. */
fun exportFileName(title: String, ext: String): String {
  val base =
    title
      .replace(forbidden, " ")
      .trim()
      .replace(Regex("\\s+"), "-")
      .take(MAX_NAME)
      .trim('-', '.')
      .ifEmpty { FALLBACK_NAME }
  return "$base.$ext"
}
