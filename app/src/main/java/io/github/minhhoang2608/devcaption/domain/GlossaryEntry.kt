package io.github.minhhoang2608.devcaption.domain

/** One glossary term. When [keepEnglish] is true the term is left in English in translations. */
data class GlossaryEntry(
  val id: Long = 0,
  val term: String,
  val translation: String,
  val keepEnglish: Boolean = false,
  val note: String? = null,
)
