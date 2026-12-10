package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.first

/**
 * Supplies the per-call inputs of the text prompt: the "Giữ thuật ngữ" setting and the glossary
 * lines that match the (masked) text. Both are read on every call, so changes apply immediately.
 */
class TextPromptInputs(
  private val settings: SettingsRepository,
  private val glossary: GlossaryRepository,
) {
  suspend fun keepTerms(): Boolean = settings.settings.first().keepTerms

  suspend fun glossaryLines(maskedText: String): List<String> =
    GlossaryApplier.promptLines(maskedText, glossary.all())
}
