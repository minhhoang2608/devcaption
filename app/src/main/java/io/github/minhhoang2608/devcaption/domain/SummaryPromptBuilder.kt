package io.github.minhhoang2608.devcaption.domain

/** Builds the prompts that turn a masked meeting transcript into a Vietnamese summary. */
object SummaryPromptBuilder {
  /** One call for a transcript part. [partCount] is 1 when the transcript fits in one call. */
  fun part(
    maskedTranscript: String,
    glossaryLines: List<String>,
    partIndex: Int = 0,
    partCount: Int = 1,
  ): Prompt {
    val lines = buildList {
      addAll(rules(glossaryLines))
      if (partCount > 1) {
        add("Đây là phần ${partIndex + 1}/$partCount của cuộc họp; chỉ tóm tắt phần này.")
      }
      add("Bản ghi có dạng \"Tên: lời nói\".")
    }
    return Prompt(system = lines.joinToString("\n"), user = maskedTranscript)
  }

  /** The last call: merges the summaries of the parts into one. */
  fun combine(partSummaries: List<String>, glossaryLines: List<String>): Prompt {
    val lines = buildList {
      addAll(rules(glossaryLines))
      add("Dưới đây là các bản tóm tắt theo thứ tự của từng phần cuộc họp.")
      add("Gộp chúng thành một bản tóm tắt duy nhất, bỏ ý trùng lặp, giữ đúng thứ tự.")
    }
    val user =
      partSummaries.mapIndexed { i, s -> "Phần ${i + 1}:\n${s.trim()}" }.joinToString("\n\n")
    return Prompt(system = lines.joinToString("\n"), user = user)
  }

  private fun rules(glossaryLines: List<String>): List<String> = buildList {
    add("Bạn tóm tắt một cuộc họp kỹ thuật (IT) bằng tiếng Việt cho một lập trình viên.")
    add("Viết gọn, theo các nhóm sau (bỏ nhóm nào không có nội dung):")
    add("- Chủ đề cuộc họp")
    add("- Các ý chính, theo thứ tự trong cuộc họp")
    add("- Quyết định đã chốt")
    add("- Việc cần làm (ai làm, hạn chót nếu có nói)")
    add("- Số liệu, ngày tháng, tên người, phiên bản được nhắc đến")
    add("- Câu hỏi còn mở")
    add("Quy tắc:")
    add("- Không thêm gì không có trong bản ghi.")
    add("- Chỗ nhận dạng giọng nói không rõ thì không đoán.")
    add("- Giữ nguyên mọi ký hiệu dạng ⟦số⟧ đúng như viết, không dịch, không sửa.")
    add("- Chỉ trả về bản tóm tắt, không lời dẫn.")
    if (glossaryLines.isNotEmpty()) {
      add("Thuật ngữ (làm theo):")
      addAll(glossaryLines)
    }
  }
}
