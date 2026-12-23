package io.github.minhhoang2608.devcaption.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.UsageCounter
import io.github.minhhoang2608.devcaption.domain.WEEK_DAYS
import io.github.minhhoang2608.devcaption.domain.WeeklyUsage
import io.github.minhhoang2608.devcaption.domain.week
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One bar of the chart. [label] is the UTC day as `dd/MM`. */
data class UsageBar(val label: String, val llmCalls: Int, val isToday: Boolean)

/** Numbers of Thống kê, already formatted. The tiles cover the same 7 days as the chart. */
data class UsageStatsUiState(
  /** Oldest first, today last. */
  val bars: List<UsageBar> = emptyList(),
  val llmTotal: String = "0",
  val offlineCalls: String = "0",
  val deepgramMinutes: String = "0",
  val sonioxMinutes: String = "0",
  /** LLM calls left today; null when it could not be read. */
  val remainingToday: String? = null,
  val loading: Boolean = true,
)

/** Usage of the last 7 UTC days. */
class UsageStatsViewModel(
  private val usageCounter: UsageCounter,
  private val clock: Clock = Clock.systemUTC(),
  private val dispatcher: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
  private val _state = MutableStateFlow(UsageStatsUiState())
  val state: StateFlow<UsageStatsUiState> = _state.asStateFlow()

  init {
    viewModelScope.launch(dispatcher) {
      _state.value =
        try {
          usageCounter.week(clock.instant()).toUi()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          UsageStatsUiState(emptyBars(), loading = false)
        }
    }
  }

  private fun emptyBars(): List<UsageBar> {
    val today = LocalDate.now(clock.withZone(ZoneOffset.UTC))
    return (WEEK_DAYS - 1 downTo 0).map { back ->
      UsageBar(dayLabel(today.minusDays(back.toLong())), 0, isToday = back == 0)
    }
  }

  companion object {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as DevCaptionApp
        UsageStatsViewModel(app.container.usageCounter)
      }
    }
  }
}

private fun WeeklyUsage.toUi() =
  UsageStatsUiState(
    bars =
      days.mapIndexed { i, day ->
        UsageBar(dayLabel(LocalDate.parse(day.date)), day.llmCalls, isToday = i == days.lastIndex)
      },
    llmTotal = formatDailyCap(llmCalls),
    offlineCalls = formatDailyCap(offlineCalls),
    deepgramMinutes = formatMinutes(deepgramMinutes),
    sonioxMinutes = formatMinutes(sonioxMinutes),
    remainingToday = formatDailyCap(remainingToday),
    loading = false,
  )

private fun dayLabel(day: LocalDate) =
  String.format(Locale.ROOT, "%02d/%02d", day.dayOfMonth, day.monthValue)

/** One decimal with a Vietnamese comma, left out when it is zero: 11.5 → "11,5", 168.0 → "168". */
fun formatMinutes(minutes: Double): String {
  val tenths = Math.round(minutes * 10).toInt()
  val whole = formatDailyCap(tenths / 10)
  return if (tenths % 10 == 0) whole else "$whole,${tenths % 10}"
}
