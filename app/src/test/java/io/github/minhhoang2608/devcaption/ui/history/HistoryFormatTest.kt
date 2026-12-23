package io.github.minhhoang2608.devcaption.ui.history

import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TranslationSource
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HistoryFormatTest {
  private val today = LocalDate.of(2026, 12, 23)

  @Test
  fun yearIsShownOnlyWhenItIsNotTheCurrentOne() {
    assertEquals("02/01", HistoryFormat.date(LocalDate.of(2026, 1, 2), today))
    assertEquals("30/12/2025", HistoryFormat.date(LocalDate.of(2025, 12, 30), today))
  }

  @Test
  fun directionAndEngineAsInTheMockup() {
    assertEquals("EN → VI", HistoryFormat.direction(Direction.EN_VI))
    assertEquals("VI → EN", HistoryFormat.direction(Direction.VI_EN))
    assertEquals("OpenRouter", HistoryFormat.engineName(TranslationSource.OPENROUTER.label))
    assertEquals("ML Kit", HistoryFormat.engineName(TranslationSource.MLKIT.label))
  }
}
