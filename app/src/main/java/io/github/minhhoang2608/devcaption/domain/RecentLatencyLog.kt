package io.github.minhhoang2608.devcaption.domain

import io.github.minhhoang2608.devcaption.domain.image.LayoutAttempt
import io.github.minhhoang2608.devcaption.domain.image.LayoutLog
import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Keeps the newest [capacity] timing lines in memory, so Cài đặt can copy them without a PC, and
 * passes every entry on to [next] (logcat on a device). A line holds timings, engine and model
 * only, never caption text or keys. The lines are lost when the app process ends.
 */
class RecentLatencyLog(
  private val capacity: Int = DEFAULT_CAPACITY,
  private val next: LatencyLog = NoLatencyLog,
  private val clock: Clock = Clock.systemUTC(),
  zone: ZoneId = ZoneId.systemDefault(),
) : LatencyLog, LayoutLog {
  private val time = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(zone)
  private val recent = ArrayDeque<String>()

  override fun reply(entry: LatencyEntry) {
    add(entry.line())
    next.reply(entry)
  }

  override fun attemptFailed(attempt: FailedAttempt) {
    add(attempt.line())
    next.attemptFailed(attempt)
  }

  override fun layoutFailed(attempt: LayoutAttempt) {
    add(attempt.line())
  }

  private fun add(text: String) {
    val line = "${time.format(clock.instant())} $text"
    synchronized(recent) {
      recent.addLast(line)
      while (recent.size > capacity) recent.removeFirst()
    }
  }

  /** Oldest first. */
  fun lines(): List<String> = synchronized(recent) { recent.toList() }

  companion object {
    const val DEFAULT_CAPACITY = 50
  }
}
