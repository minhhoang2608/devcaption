package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.domain.Direction
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object HistoryFormat {
  private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")
  private val dayMonthYear = DateTimeFormatter.ofPattern("dd/MM/yyyy")

  /** "21/12"; the year is added when it is not the current one. */
  fun date(date: LocalDate, today: LocalDate): String =
    (if (date.year == today.year) dayMonth else dayMonthYear).format(date)

  fun direction(direction: Direction): String =
    if (direction == Direction.EN_VI) "EN → VI" else "VI → EN"

  /** The stored label is "OpenRouter · free"; a row only has room for the name. */
  fun engineName(label: String): String = label.substringBefore(" · ")
}
