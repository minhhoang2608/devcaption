package io.github.minhhoang2608.devcaption.data.image

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer as MlKitClient
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.minhhoang2608.devcaption.data.mlkit.await
import io.github.minhhoang2608.devcaption.domain.image.LoadedImage
import io.github.minhhoang2608.devcaption.domain.image.RecognizedLine
import io.github.minhhoang2608.devcaption.domain.image.TextBox
import io.github.minhhoang2608.devcaption.domain.image.TextRecognizer

/** One line as ML Kit reports it, without the SDK types. */
data class LineData(val text: String, val box: TextBox?)

/** On-device Latin text recognition with the bundled ML Kit model. */
class MlKitTextRecognizer(
  private val client: MlKitClient = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
) : TextRecognizer {
  override suspend fun recognize(image: LoadedImage): List<RecognizedLine> {
    require(image is BitmapLoadedImage) { "Unsupported image type" }
    val result = client.process(InputImage.fromBitmap(image.bitmap, 0)).await()
    val lines =
      result.textBlocks.flatMap { block ->
        block.lines.map { line ->
          LineData(
            line.text,
            line.boundingBox?.let { TextBox(it.left, it.top, it.right, it.bottom) },
          )
        }
      }
    return toRecognizedLines(lines)
  }

  companion object {
    /** Numbers lines from 1 in the given order and skips lines without a box or text. */
    fun toRecognizedLines(lines: List<LineData>): List<RecognizedLine> {
      val out = mutableListOf<RecognizedLine>()
      for (l in lines) {
        val box = l.box ?: continue
        if (l.text.isBlank()) continue
        out += RecognizedLine(out.size + 1, l.text, box)
      }
      return out
    }
  }
}
