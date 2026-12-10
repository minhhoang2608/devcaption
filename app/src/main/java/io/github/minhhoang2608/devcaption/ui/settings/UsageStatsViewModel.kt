package io.github.minhhoang2608.devcaption.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.domain.DailyUsage
import io.github.minhhoang2608.devcaption.domain.UsageCounter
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

data class UsageDayRow(
  val date: String,
  val llmCalls: Int,
  val offlineCalls: Int,
  val deepgramMinutes: String,
  val sonioxMinutes: String = "0.0",
)

data class UsageStatsUiState(
  val rows: List<UsageDayRow> = emptyList(),
  val loading: Boolean = true,
)

/** Usage of the last 7 UTC days, newest first. */
class UsageStatsViewModel(
  private val usageCounter: UsageCounter,
  private val clock: Clock = Clock.systemUTC(),
  private val dispatcher: CoroutineDispatcher = Dispatchers.Main,
) : ViewModel() {
  private val _state = MutableStateFlow(UsageStatsUiState())
  val state: StateFlow<UsageStatsUiState> = _state.asStateFlow()

  init {
    viewModelScope.launch(dispatcher) {
      val days =
        try {
          usageCounter.lastDays(clock.instant(), DAYS)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          zeroDays()
        }
      _state.value = UsageStatsUiState(days.reversed().map { it.toRow() }, loading = false)
    }
  }

  private fun zeroDays(): List<DailyUsage> {
    val today = LocalDate.now(clock.withZone(ZoneOffset.UTC))
    return (DAYS - 1 downTo 0).map { DailyUsage(today.minusDays(it.toLong()).toString(), 0, 0, 0) }
  }

  private fun DailyUsage.toRow() =
    UsageDayRow(
      date,
      llmCalls,
      offlineCalls,
      formatMinutes(deepgramSeconds),
      formatMinutes(sonioxSeconds),
    )

  private fun formatMinutes(seconds: Int) = String.format(Locale.ROOT, "%.1f", seconds / 60.0)

  companion object {
    const val DAYS = 7

    val Factory: ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as DevCaptionApp
        UsageStatsViewModel(app.container.usageCounter)
      }
    }
  }
}
