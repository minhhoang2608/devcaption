package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox

/** Recognised lines and AI replies for a chat screenshot and a blog page. */
object LayoutFixtures {
  private fun line(i: Int, text: String) =
    RecognizedLine(i, text, TextBox(0, i * 40, 500, i * 40 + 30))

  val CHAT_LINES =
    listOf(
      line(1, "Minh"),
      line(2, "Is the build green?"),
      line(3, "10:01"),
      line(4, "Yes, deploy it."),
      line(5, "10:02"),
      line(6, "Minh"),
      line(7, "Done."),
      line(8, "10:03"),
      line(9, "Any news?"),
    )

  const val CHAT_REPLY =
    """{"blocks":[
      {"type":"message","side":"left","sender":"A","sender_line":1,"lines":[2],"time_line":3},
      {"type":"message","side":"right","sender":"B","lines":[4],"time_line":5},
      {"type":"message","side":"left","sender":"A","sender_line":6,"lines":[7],"time_line":8},
      {"type":"message","side":"left","sender":"C","lines":[9]}
    ]}"""

  val BLOG_LINES =
    listOf(
      line(1, "Getting started"),
      line(2, "Install"),
      line(3, "Details"),
      line(4, "• First step"),
      line(5, "2. Second step"),
      line(6, "val x = 1"),
      line(7, "Name"),
      line(8, "Value"),
      line(9, "Closing words"),
    )

  val BLOG_REPLY =
    """```json
    {"blocks":[
      {"type":"heading","level":1,"lines":[1]},
      {"type":"heading","level":2,"lines":[2]},
      {"type":"heading","level":5,"lines":[3]},
      {"type":"list_item","marker":"•","lines":[4]},
      {"type":"list_item","marker":"2.","lines":[5]},
      {"type":"code","lines":[6]},
      {"type":"table_cell","table":0,"row":0,"col":0,"lines":[7]},
      {"type":"table_cell","table":0,"row":0,"col":1,"lines":[8]},
      {"type":"paragraph","lines":[9]}
    ]}
    ```"""

  const val MALFORMED_REPLY = """{"blocks":[{"type":"paragraph","lines":[1,2"""
}
