package io.github.minhhoang2608.devcaption.ui.keys

import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.SpeechSource

/** The keys Trực tiếp needs: every [required] one, and one of [anyOf] when it is not empty. */
data class KeyRequirement(val required: Set<KeyService>, val anyOf: List<KeyService> = emptyList())

/** Tự động uses Deepgram first and Soniox when Deepgram is not usable, so either key is enough. */
fun liveKeyRequirement(source: SpeechSource): KeyRequirement =
  when (source) {
    SpeechSource.DEEPGRAM -> KeyRequirement(setOf(KeyService.DEEPGRAM))
    SpeechSource.SONIOX -> KeyRequirement(setOf(KeyService.SONIOX))
    SpeechSource.AUTO -> KeyRequirement(emptySet(), listOf(KeyService.DEEPGRAM, KeyService.SONIOX))
  }
