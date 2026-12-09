package io.github.minhhoang2608.devcaption.domain

/** A chat prompt: [system] instructions, [user] text and sampling [temperature]. */
data class Prompt(val system: String, val user: String, val temperature: Double = 0.2)

/** Builds the IT translation prompt (docs/tech-stack.md section 6). */
object PromptBuilder {
  fun text(
    direction: Direction,
    keepTerms: Boolean,
    glossaryLines: List<String>,
    maskedText: String,
  ): Prompt =
    Prompt(
      system = systemLines(direction, keepTerms, glossaryLines).joinToString("\n"),
      user = maskedText,
    )

  /** Live-caption prompt: the text rules plus the last three (en → vi) pairs as context. */
  fun live(
    direction: Direction,
    keepTerms: Boolean,
    glossaryLines: List<String>,
    context: List<ContextPair>,
    maskedText: String,
  ): Prompt {
    val lines = buildList {
      addAll(systemLines(direction, keepTerms, glossaryLines))
      add("Ngữ cảnh 3 câu trước:")
      if (context.isEmpty()) add("- (chưa có)")
      else context.takeLast(3).forEach { add("- ${it.en} → ${it.vi}") }
      add("Dịch ngắn gọn, giữ ý, không thêm thông tin.")
    }
    return Prompt(system = lines.joinToString("\n"), user = maskedText)
  }

  private fun systemLines(
    direction: Direction,
    keepTerms: Boolean,
    glossaryLines: List<String>,
  ): List<String> {
    val (from, to) =
      when (direction) {
        Direction.EN_VI -> "tiếng Anh" to "tiếng Việt"
        Direction.VI_EN -> "tiếng Việt" to "tiếng Anh"
      }
    val rule2 = if (keepTerms) "Giữ tiếng Anh" else "Dịch"
    val rule3 = "3. Bắt buộc theo bảng thuật ngữ:"
    return buildList {
      add("Bạn là phiên dịch viên chuyên ngành phần mềm.")
      add("Dịch từ $from sang $to.")
      add("Quy tắc:")
      add(
        "1. Giữ nguyên code block, inline code, tên biến, hàm, class, đường dẫn, URL, lệnh, log, " +
          "mã lỗi, và mọi chỗ giữ dạng ⟦số⟧ đúng vị trí."
      )
      add("2. $rule2 các thuật ngữ IT phổ biến (deploy, merge, pull request...).")
      if (glossaryLines.isEmpty()) add("$rule3 (không có)") else add(rule3)
      addAll(glossaryLines)
      add("4. Văn phong tự nhiên như kỹ sư Việt Nam trao đổi.")
      add("5. Chỉ trả về bản dịch, không giải thích.")
    }
  }
}
