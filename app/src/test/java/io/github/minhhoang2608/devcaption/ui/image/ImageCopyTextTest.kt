package io.github.minhhoang2608.devcaption.ui.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation
import io.github.minhhoang2608.devcaption.domain.image.MessageInfo
import io.github.minhhoang2608.devcaption.domain.image.MessageSide
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageCopyTextTest {
  private fun line(t: String) = RecognizedLine(1, t, TextBox(0, 0, 1, 1))

  private fun result(vararg blocks: ImageBlock) =
    ImageTranslation(
      blocks.toList(),
      source = TranslationSource.OPENROUTER,
      direction = Direction.EN_VI,
    )

  @Test
  fun mixedBlocksCopyInReadingOrder() {
    val text =
      copyText(
        result(
          ImageBlock(listOf(line("Title")), BlockType.HEADING, translation = "Tiêu đề", level = 1),
          ImageBlock(
            listOf(line("Hi")),
            BlockType.MESSAGE,
            translation = "Chào",
            message = MessageInfo(MessageSide.LEFT, "Minh"),
          ),
          ImageBlock(listOf(line("val x = 1")), BlockType.CODE, translation = "sai"),
          ImageBlock(listOf(line("Last"))),
        )
      )
    assertEquals("Tiêu đề\nMinh: Chào\nval x = 1\nLast", text)
  }
}
