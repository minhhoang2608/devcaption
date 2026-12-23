package io.github.minhhoang2608.devcaption.ui.glossary

import android.content.Context
import android.net.Uri
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes glossary CSV text by URI string, so the ViewModel needs no Activity. */
interface GlossaryFileIo {
  /** @throws IOException when the file cannot be read or is not valid UTF-8. */
  suspend fun read(uri: String): String

  /** @throws IOException when the file cannot be written. */
  suspend fun write(uri: String, text: String)
}

class ContentResolverGlossaryFileIo(private val context: Context) : GlossaryFileIo {
  override suspend fun read(uri: String): String =
    withContext(Dispatchers.IO) {
      val stream =
        context.contentResolver.openInputStream(Uri.parse(uri)) ?: throw IOException("no stream")
      stream.use { decodeUtf8Strict(it.readBytes()) }
    }

  override suspend fun write(uri: String, text: String) =
    withContext(Dispatchers.IO) {
      val stream =
        context.contentResolver.openOutputStream(Uri.parse(uri), "wt")
          ?: throw IOException("no stream")
      stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}

/**
 * Decodes [bytes] as UTF-8 and refuses anything else: bad bytes must never become U+FFFD.
 *
 * @throws java.nio.charset.CharacterCodingException (an [IOException]) on malformed input.
 */
internal fun decodeUtf8Strict(bytes: ByteArray): String =
  Charsets.UTF_8.newDecoder()
    .onMalformedInput(CodingErrorAction.REPORT)
    .onUnmappableCharacter(CodingErrorAction.REPORT)
    .decode(ByteBuffer.wrap(bytes))
    .toString()
