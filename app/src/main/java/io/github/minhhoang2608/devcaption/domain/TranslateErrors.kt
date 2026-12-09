package io.github.minhhoang2608.devcaption.domain

/** Typed translation failures. The fallback chain catches these and moves to the next engine. */
sealed class TranslateException(message: String) : Exception(message)

/**
 * An engine returned text whose `⟦n⟧` placeholders do not match the masked input. The message holds
 * only the error code and index, never user text.
 */
class PlaceholderMismatch(val error: PlaceholderError, val index: Int?) :
  TranslateException("${error.code}${index?.let { " at $it" } ?: ""}")
