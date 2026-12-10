package io.github.minhhoang2608.devcaption.data.mlkit

import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import io.github.minhhoang2608.devcaption.domain.Direction

/** Real [OfflineTranslator]. Clients are built lazily, one per direction. */
class MlKitOfflineTranslator : OfflineTranslator {
  private val enToVi: Translator by lazy {
    client(TranslateLanguage.ENGLISH, TranslateLanguage.VIETNAMESE)
  }
  private val viToEn: Translator by lazy {
    client(TranslateLanguage.VIETNAMESE, TranslateLanguage.ENGLISH)
  }

  private fun client(from: String, to: String): Translator =
    Translation.getClient(
      TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
    )

  override suspend fun translate(text: String, direction: Direction): String =
    when (direction) {
        Direction.EN_VI -> enToVi
        Direction.VI_EN -> viToEn
      }
      .translate(text)
      .await()
}
