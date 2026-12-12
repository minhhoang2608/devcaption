package io.github.minhhoang2608.devcaption.domain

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
) : LatencyLog {
  private val time = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(zone)
  private val recent = ArrayDeque<String>()

  override fun reply(entry: LatencyEntry) {
    val line = "${time.format(clock.instant())} ${entry.line()}"
    synchronized(recent) {
      recent.addLast(line)
      while (recent.size > capacity) recent.removeFirst()
    }
    next.reply(entry)
  }

  /** Oldest first. */
  fun lines(): List<String> = synchronized(recent) { recent.toList() }

  companion object {
    const val DEFAULT_CAPACITY = 50
  }
}
