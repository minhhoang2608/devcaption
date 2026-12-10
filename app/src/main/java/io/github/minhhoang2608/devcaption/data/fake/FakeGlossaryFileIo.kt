package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryFileIo
import java.io.IOException

class FakeGlossaryFileIo(
  val files: MutableMap<String, String> = mutableMapOf(),
  var failReads: Boolean = false,
  var failWrites: Boolean = false,
) : GlossaryFileIo {
  override suspend fun read(uri: String): String {
    if (failReads) throw IOException("read failed")
    return files[uri] ?: throw IOException("missing $uri")
  }

  override suspend fun write(uri: String, text: String) {
    if (failWrites) throw IOException("write failed")
    files[uri] = text
  }
}
