package io.github.minhhoang2608.devcaption.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the user told us about one speaker of the current session. */
data class SpeakerInfo(val name: String? = null, val isMe: Boolean = false)

/** Per-session speaker names and the "Tôi" flag, keyed by the speaker index of the engine. */
interface SpeakerDirectory {
  val speakers: StateFlow<Map<Int, SpeakerInfo>>

  /** A blank [name] clears the custom name. */
  fun rename(index: Int, name: String)

  fun setMe(index: Int, isMe: Boolean)

  /** The custom name, or "Người N" when there is none. */
  fun displayName(index: Int): String

  fun isMe(index: Int): Boolean

  /** Forgets names and flags for a new session. */
  fun reset()
}

/** Directory that never marks anyone as "Tôi"; the default for callers that have none. */
object NoSpeakerDirectory : SpeakerDirectory {
  override val speakers: StateFlow<Map<Int, SpeakerInfo>> =
    kotlinx.coroutines.flow.MutableStateFlow(emptyMap<Int, SpeakerInfo>()).asStateFlow()

  override fun rename(index: Int, name: String) = Unit

  override fun setMe(index: Int, isMe: Boolean) = Unit

  override fun displayName(index: Int): String = "Người ${index + 1}"

  override fun isMe(index: Int): Boolean = false

  override fun reset() = Unit
}

class InMemorySpeakerDirectory(
  private val labels: SpeakerLabels,
  initial: Map<Int, SpeakerInfo> = emptyMap(),
) : SpeakerDirectory {
  private val preset = initial
  private val _speakers = MutableStateFlow(initial)
  override val speakers: StateFlow<Map<Int, SpeakerInfo>> = _speakers.asStateFlow()

  override fun rename(index: Int, name: String) =
    change(index) { it.copy(name = name.trim().ifEmpty { null }) }

  override fun setMe(index: Int, isMe: Boolean) = change(index) { it.copy(isMe = isMe) }

  override fun displayName(index: Int): String = _speakers.value[index]?.name ?: labels.label(index)

  override fun isMe(index: Int): Boolean = _speakers.value[index]?.isMe == true

  override fun reset() {
    _speakers.value = preset
  }

  private fun change(index: Int, transform: (SpeakerInfo) -> SpeakerInfo) {
    _speakers.update { map ->
      val next = transform(map[index] ?: SpeakerInfo())
      // Keep unnamed, not-me speakers only when the preset lists them.
      if (next == SpeakerInfo() && index !in preset) map - index else map + (index to next)
    }
  }
}
