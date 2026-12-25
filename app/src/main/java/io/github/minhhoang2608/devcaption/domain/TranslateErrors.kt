package io.github.minhhoang2608.devcaption.domain

/** Typed translation failures. The fallback chain catches these and moves to the next engine. */
sealed class TranslateException(message: String) : Exception(message)

/**
 * An engine returned text whose `⟦n⟧` placeholders do not match the masked input. The message holds
 * only the error code and index, never user text.
 */
class PlaceholderMismatch(val error: PlaceholderError, val index: Int?) :
  TranslateException("${error.code}${index?.let { " at $it" } ?: ""}")

/** OpenRouter failures. Messages are fixed codes, never a body, URL or key. */
class RateLimited : TranslateException("openrouter_429")

class NoCredit : TranslateException("openrouter_402")

class InvalidKey : TranslateException("openrouter_401")

class ModelNotFound(val code: Int = 404) : TranslateException("openrouter_model_not_found")

class Timeout : TranslateException("openrouter_timeout")

class ServerError(val code: Int) : TranslateException("openrouter_$code")

class EmptyResponse : TranslateException("openrouter_empty")

/** The model answered a short text like a chat instead of translating it. */
class ChatReply : TranslateException("reply_not_translation")
