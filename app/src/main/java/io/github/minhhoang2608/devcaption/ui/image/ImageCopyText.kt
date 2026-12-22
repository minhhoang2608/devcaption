package io.github.minhhoang2608.devcaption.ui.image

import io.github.minhhoang2608.devcaption.domain.image.BlockType
import io.github.minhhoang2608.devcaption.domain.image.ImageTranslation

/** Text for "Sao chép" in reading order: messages with their sender, code as it was read. */
fun copyText(result: ImageTranslation): String =
  result.blocks.joinToString("\n") { block ->
    val body = block.translation ?: block.text
    when {
      block.type == BlockType.CODE -> block.text
      block.type == BlockType.MESSAGE && block.message != null -> "${block.message.sender}: $body"
      else -> body
    }
  }
