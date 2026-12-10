package io.github.minhhoang2608.devcaption.ui.glossary

import android.content.Context
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes glossary CSV text by URI string, so the ViewModel needs no Activity. */
interface GlossaryFileIo {
  /** @throws IOException when the file cannot be read. */
  suspend fun read(uri: String): String

  /** @throws IOException when the file cannot be written. */
  suspend fun write(uri: String, text: String)
}

class ContentResolverGlossaryFileIo(private val context: Context) : GlossaryFileIo {
  override suspend fun read(uri: String): String =
    withContext(Dispatchers.IO) {
      val stream =
        context.contentResolver.openInputStream(Uri.parse(uri)) ?: throw IOException("no stream")
      stream.use { it.readBytes().toString(Charsets.UTF_8) }
    }

  override suspend fun write(uri: String, text: String) =
    withContext(Dispatchers.IO) {
      val stream =
        context.contentResolver.openOutputStream(Uri.parse(uri), "wt")
          ?: throw IOException("no stream")
      stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
