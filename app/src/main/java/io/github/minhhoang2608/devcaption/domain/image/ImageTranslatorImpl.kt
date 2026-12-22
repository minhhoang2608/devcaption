package io.github.minhhoang2608.devcaption.domain.image

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.HistoryItem
import io.github.minhhoang2608.devcaption.domain.HistoryRepository
import io.github.minhhoang2608.devcaption.domain.PlaceholderError
import io.github.minhhoang2608.devcaption.domain.PlaceholderMismatch
import io.github.minhhoang2608.devcaption.domain.TranslateEngine
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Reads an image, arranges the lines into blocks and translates the non-code blocks through
 * [engine] (the text chain: mask, prompt, OpenRouter, ML Kit). Blocks travel in turns of at most
 * [maxTurnChars] characters, separated by boundary tokens. Code blocks are never sent. One History
 * entry is written on success. Recognised text is never logged.
 */
class ImageTranslatorImpl(
  private val source: ImageSource,
  private val recognizer: TextRecognizer,
  private val engine: TranslateEngine,
  private val history: HistoryRepository,
  private val clock: Clock,
  private val maxTurnChars: Int = DEFAULT_TURN_CHARS,
) : ImageTranslator {

  private class Read(val ref: ImageRef, val lines: List<RecognizedLine>)

  @Volatile private var lastRead: Read? = null

  override fun translate(ref: ImageRef, direction: Direction?): Flow<ImageProgress> = flow {
    emit(ImageProgress.Reading)
    val cached = lastRead?.takeIf { it.ref == ref && direction != null }
    val lines: List<RecognizedLine>
    if (cached != null) {
      lines = cached.lines
    } else {
      val image =
        try {
          source.open(ref)
        } catch (e: ImageOpenError) {
          emit(ImageProgress.OpenFailed)
          return@flow
        }
      lines = recognizer.recognize(image)
      if (lines.none { it.text.isNotBlank() }) {
        emit(ImageProgress.NoText)
        return@flow
      }
      lastRead = Read(ref, lines)
    }
    val dir = direction ?: ImageDirection.detect(lines)
    val blocks = SimpleLayout.build(lines)
    if (blocks.isEmpty()) {
      emit(ImageProgress.NoText)
      return@flow
    }
    emit(ImageProgress.Translating)
    val result =
      try {
        translateBlocks(blocks, dir)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        emit(ImageProgress.Failed(e))
        return@flow
      }
    saveHistory(result)
    emit(ImageProgress.Done(result))
  }

  private suspend fun translateBlocks(blocks: List<ImageBlock>, dir: Direction): ImageTranslation {
    val translations = arrayOfNulls<String>(blocks.size)
    var allOnline = true
    for (turn in turns(blocks)) {
      val text =
        turn.joinToString("") { (i, b) ->
          (if (turn.first().first == i) "" else BlockBoundary.token(i)) + b.text
        }
      val r = engine.translate(text, dir)
      if (r.source != TranslationSource.OPENROUTER) allOnline = false
      val parts = BlockBoundary.split(r.text).map { it.trim() }
      if (parts.size != turn.size) {
        throw PlaceholderMismatch(PlaceholderError.MISSING, null)
      }
      turn.forEachIndexed { k, (i, _) -> translations[i] = parts[k] }
    }
    val out =
      blocks.mapIndexed { i, b ->
        if (b.type == BlockType.CODE) b.copy(translation = b.text)
        else b.copy(translation = translations[i])
      }
    return ImageTranslation(
      blocks = out,
      source = if (allOnline) TranslationSource.OPENROUTER else TranslationSource.MLKIT,
      direction = dir,
    )
  }

  /** Non-code blocks (with their index) packed in order into turns of about [maxTurnChars]. */
  private fun turns(blocks: List<ImageBlock>): List<List<Pair<Int, ImageBlock>>> {
    val turns = mutableListOf<MutableList<Pair<Int, ImageBlock>>>()
    var size = 0
    blocks.forEachIndexed { i, b ->
      if (b.type == BlockType.CODE) return@forEachIndexed
      val len = b.text.length + BlockBoundary.token(i).length
      val current = turns.lastOrNull()
      if (current == null || size + len > maxTurnChars) {
        turns += mutableListOf(i to b)
        size = b.text.length
      } else {
        current += i to b
        size += len
      }
    }
    return turns
  }

  private suspend fun saveHistory(result: ImageTranslation) {
    try {
      history.add(
        HistoryItem(
          source = result.blocks.joinToString("\n") { it.text },
          result = result.plainText(),
          direction = result.direction,
          engine = result.source.label,
          createdAt = clock.millis(),
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      // Storage problems must not break the translation.
    }
  }

  private companion object {
    const val DEFAULT_TURN_CHARS = 1_500
  }
}
