package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.domain.ReadinessFix
import io.github.minhhoang2608.devcaption.domain.ReadinessKind
import io.github.minhhoang2608.devcaption.domain.ReadinessRow
import io.github.minhhoang2608.devcaption.domain.SessionSummary
import io.github.minhhoang2608.devcaption.ui.history.SessionFormat
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** From this font scale on, texts that share a line go under each other. */
private const val STACK_FONT_SCALE = 1.3f

/** Trực tiếp before listening (mockup LiveIdle). */
@Composable
internal fun LiveIdleScreen(
  state: LiveUiState,
  onStart: () -> Unit,
  onFix: (ReadinessFix) -> Unit,
  onContinue: (Long) -> Unit,
  modifier: Modifier = Modifier,
  zone: ZoneId = ZoneId.systemDefault(),
) {
  Column(
    modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .testTag("live_idle")
      .padding(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = 16.dp + LocalShellBottomInset.current,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(
      Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 22.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      StartButton(onStart)
      Text(
        stringResource(R.string.live_idle_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 280.dp),
      )
    }
    if (state.readiness.isNotEmpty()) {
      Column(Modifier.card().padding(vertical = 6.dp)) {
        state.readiness.forEach { ReadinessItem(it, state.remainingLlmCalls, onFix) }
      }
    }
    state.latestSession?.let { LatestSession(it, state.nowMillis, zone, onContinue) }
  }
}

@Composable
private fun Modifier.card(): Modifier =
  fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface)

@Composable internal fun largeFont(): Boolean = LocalDensity.current.fontScale > STACK_FONT_SCALE

/** The round microphone and its name are one button; only the inner circle shows the press. */
@Composable
private fun StartButton(onStart: () -> Unit) {
  val colors = LocalDevCaptionColors.current
  val interaction = remember { MutableInteractionSource() }
  Column(
    Modifier.testTag("live_start_stop")
      .clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClick = onStart,
      ),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      Modifier.size(168.dp)
        .gradientCircle(135f, MaterialTheme.colorScheme.primaryContainer, colors.containerAlt),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        Modifier.size(120.dp)
          .testTag("live_start_circle")
          .clip(CircleShape)
          .gradientCircle(100f, colors.gradStart, colors.gradEnd)
          .indication(interaction, LocalIndication.current),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painterResource(R.drawable.ic_tab_live),
          contentDescription = null,
          modifier = Modifier.size(56.dp),
          tint = colors.onGrad,
        )
      }
    }
    Text(
      stringResource(R.string.live_start),
      style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp),
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
  }
}

internal fun Modifier.gradientCircle(angle: Float, from: Color, to: Color): Modifier =
  drawWithCache {
    val (start, end) = cssGradientLine(angle, size)
    val brush = Brush.linearGradient(listOf(from, to), start = start, end = end)
    onDrawBehind { drawCircle(brush) }
  }

/** A ready row only informs; a row that is not ready is a button to the place that fixes it. */
@Composable
private fun ReadinessItem(row: ReadinessRow, remainingCalls: Int?, onFix: (ReadinessFix) -> Unit) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  val fix = row.fixTarget
  Row(
    Modifier.fillMaxWidth()
      .testTag("live_ready_${row.kind.name.lowercase()}")
      .then(
        if (fix != null) Modifier.clickable(role = Role.Button) { onFix(fix) }
        else Modifier.semantics(mergeDescendants = true) {}
      )
      .heightIn(min = 60.dp)
      .padding(horizontal = 18.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      Modifier.size(36.dp)
        .background(if (row.ready) colors.success else colors.warning, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painterResource(if (row.ready) R.drawable.ic_check else R.drawable.ic_close),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = if (row.ready) colors.onSuccess else colors.onWarning,
      )
    }
    val name = rowName(row)
    val detail = rowDetail(row, remainingCalls)
    val nameStyle = MaterialTheme.typography.bodyLarge
    val detailStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp)
    if (row.ready && !largeFont()) {
      Text(name, Modifier.weight(1f), style = nameStyle, color = scheme.onSurface)
      Text(detail, style = detailStyle, color = scheme.onSurfaceVariant)
    } else {
      // The reasons are longer than "Sẵn sàng", so they get their own line.
      Column(Modifier.weight(1f)) {
        Text(name, style = nameStyle, color = scheme.onSurface)
        Text(detail, style = detailStyle, color = scheme.onSurfaceVariant)
      }
    }
    if (fix != null) {
      Icon(
        painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = scheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun rowName(row: ReadinessRow): String =
  when (row.kind) {
    ReadinessKind.MIC -> stringResource(R.string.live_ready_mic)
    // Engine names are proper nouns, never translated.
    ReadinessKind.SPEECH -> if (row.service == KeyService.SONIOX) "Soniox" else "Deepgram"
    ReadinessKind.TRANSLATE -> stringResource(R.string.live_ready_translate)
  }

@Composable
private fun rowDetail(row: ReadinessRow, remainingCalls: Int?): String {
  val reason = row.reason
  return when {
    reason != null -> stringResource(reason.textRes)
    row.kind == ReadinessKind.MIC -> stringResource(R.string.live_ready_mic_granted)
    row.kind == ReadinessKind.TRANSLATE && remainingCalls != null ->
      stringResource(R.string.live_ready_calls_left, remainingCalls)
    else -> stringResource(R.string.live_ready_ok)
  }
}

@Composable
private fun LatestSession(
  session: SessionSummary,
  nowMillis: Long,
  zone: ZoneId,
  onContinue: (Long) -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  Text(
    stringResource(R.string.live_latest_session),
    style =
      MaterialTheme.typography.titleSmall.copy(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    color = scheme.onBackground,
    modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp).semantics { heading() },
  )
  val info: @Composable (Modifier) -> Unit = { modifier ->
    Column(modifier.semantics(mergeDescendants = true) {}) {
      Text(
        session.title,
        style = MaterialTheme.typography.bodyLarge,
        color = scheme.onSurface,
        modifier = Modifier.testTag("live_latest_title"),
      )
      Text(
        sessionTime(session.startedAtMillis, nowMillis, zone) +
          " · " +
          SessionFormat.durationText(session.durationSec),
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant,
      )
    }
  }
  val button: @Composable () -> Unit = {
    Button(
      onClick = { onContinue(session.id) },
      modifier = Modifier.heightIn(min = 48.dp).testTag("live_continue"),
      shape = PillShape,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = scheme.primaryContainer,
          contentColor = scheme.onPrimaryContainer,
        ),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Text(stringResource(R.string.live_continue), style = MaterialTheme.typography.labelLarge)
    }
  }
  val card = Modifier.card().testTag("live_latest").padding(horizontal = 18.dp, vertical = 14.dp)
  if (largeFont()) {
    Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
      info(Modifier.fillMaxWidth())
      button()
    }
  } else {
    Row(
      card,
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      info(Modifier.weight(1f))
      button()
    }
  }
}

private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")
private val dayMonthYear = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** "Hôm nay, 14:00", "Hôm qua, 14:00", "21/12, 09:30"; the year shows only when it is another. */
@Composable
internal fun sessionTime(startMillis: Long, nowMillis: Long, zone: ZoneId): String {
  val day = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
  val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
  val time = SessionFormat.startTime(startMillis, zone)
  return when (day) {
    today -> stringResource(R.string.live_latest_today, time)
    today.minusDays(1) -> stringResource(R.string.live_latest_yesterday, time)
    else -> "${(if (day.year == today.year) dayMonth else dayMonthYear).format(day)}, $time"
  }
}
