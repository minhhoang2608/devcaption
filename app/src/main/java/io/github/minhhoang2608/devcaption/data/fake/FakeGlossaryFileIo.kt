package io.github.minhhoang2608.devcaption.data.fake

import io.github.minhhoang2608.devcaption.ui.glossary.GlossaryFileIo
import java.io.IOException

class FakeGlossaryFileIo(
  val files: MutableMap<String, String> = mutableMapOf(),
  var failReads: Boolean = false,
  var failWrites: Boolean = false,
  var failWith: Throwable? = null,
) : GlossaryFileIo {
  override suspend fun read(uri: String): String {
    failWith?.let { throw it }
    if (failReads) throw IOException("read failed")
    return files[uri] ?: throw IOException("missing $uri")
  }

  override suspend fun write(uri: String, text: String) {
    failWith?.let { throw it }
    if (failWrites) throw IOException("write failed")
    files[uri] = text
  }
}
