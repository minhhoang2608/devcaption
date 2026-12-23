package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine

/**
 * The thin bar right under the top bar (design README § Thành phần chung): `alert` for an error,
 * `warning` when the app went on offline. A tap closes it.
 */
@Composable
internal fun ErrorBar(kind: TranslateErrorKind, onDismiss: () -> Unit, onOpenSettings: () -> Unit) {
  val colors = LocalDevCaptionColors.current
  val content = if (kind.isFallback) colors.onWarning else colors.onAlert
  val hasAction = kind == TranslateErrorKind.PACK_MISSING
  Row(
    Modifier.padding(horizontal = 16.dp)
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(if (kind.isFallback) colors.warning else colors.alert)
      .semantics { liveRegion = LiveRegionMode.Polite }
      .clickable(onClick = onDismiss)
      .testTag("translate_error")
      .heightIn(min = 48.dp)
      .padding(start = 16.dp, end = if (hasAction) 6.dp else 16.dp)
      .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      stringResource(kind.message),
      Modifier.weight(1f),
      style = MaterialTheme.typography.labelLarge,
      color = content,
    )
    if (hasAction) {
      Box(
        Modifier.testTag("translate_error_settings")
          .heightIn(min = 48.dp)
          .clip(PillShape)
          .background(colors.surface)
          .clickable(role = Role.Button, onClick = onOpenSettings)
          .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          stringResource(R.string.action_settings),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = content,
        )
      }
    }
  }
}

/** NoKey has no copy in docs/design yet, so only InvalidKey renders a line. */
@Composable
internal fun WarningLine(warning: TranslateWarning) {
  val text =
    when (warning) {
      TranslateWarning.InvalidKey -> R.string.translate_error_invalid_key
      TranslateWarning.NoModelAvailable -> R.string.translate_error_no_model_available
      else -> return
    }
  Text(
    stringResource(text),
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.testTag("translate_warning"),
  )
}

@Composable
internal fun LanguageRow(direction: Direction, onSwap: () -> Unit) {
  val en = stringResource(R.string.lang_en)
  val vi = stringResource(R.string.lang_vi)
  val (from, to) = if (direction == Direction.EN_VI) en to vi else vi to en
  Row(
    Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    LanguageChip(from, Modifier.weight(1f))
    // Design `em`: a bare ⇄ glyph (18sp, primary), no button chrome, still a 48dp touch target.
    Box(
      Modifier.testTag("translate_swap")
        .minimumInteractiveComponentSize()
        .clickable(role = Role.Button, onClick = onSwap),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        stringResource(R.string.translate_swap_cd),
        color = MaterialTheme.colorScheme.primary,
        fontSize = 18.sp,
      )
    }
    LanguageChip(to, Modifier.weight(1f))
  }
}

@Composable
private fun LanguageChip(label: String, modifier: Modifier) {
  Box(
    modifier
      .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
      .padding(7.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
  }
}

/**
 * "Dịch bằng" with one pill per engine (#320). [locked] ("Chỉ dùng offline" in Cài đặt) keeps ML
 * Kit selected and disables the OpenRouter pill.
 */
@Composable
internal fun EngineSelector(engine: TextEngine, locked: Boolean, onChange: (TextEngine) -> Unit) {
  Row(
    Modifier.fillMaxWidth().selectableGroup().testTag("translate_engine"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      stringResource(R.string.translate_engine_label),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    EngineOption(
      stringResource(R.string.translate_engine_openrouter),
      "translate_engine_openrouter",
      selected = engine == TextEngine.OPENROUTER,
      enabled = !locked,
      onClick = { onChange(TextEngine.OPENROUTER) },
    )
    EngineOption(
      stringResource(R.string.translate_engine_mlkit),
      "translate_engine_mlkit",
      selected = engine == TextEngine.MLKIT,
      enabled = true,
      onClick = { onChange(TextEngine.MLKIT) },
    )
  }
}

@Composable
private fun EngineOption(
  label: String,
  tag: String,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  ActionPill(
    label,
    tag,
    Modifier.selectable(
      selected = selected,
      enabled = enabled,
      role = Role.RadioButton,
      onClick = onClick,
    ),
    modifier = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA),
    selected = selected,
  )
}

internal const val DISABLED_ALPHA = 0.38f

/**
 * Outlined result action from the design (`.btns span`): 1dp outline, 99dp radius, 12sp SemiBold,
 * at least 32dp tall, inside a 48dp touch target. [selected] fills it with `primaryContainer`, the
 * design's "on" colour (as in the bottom navigation).
 */
@Composable
internal fun ActionPill(
  label: String,
  tag: String,
  interaction: Modifier,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
) {
  val shape = RoundedCornerShape(99.dp)
  val scheme = MaterialTheme.colorScheme
  Box(
    modifier
      .testTag(tag)
      .minimumInteractiveComponentSize()
      .heightIn(min = 32.dp)
      .clip(shape)
      .background(if (selected) scheme.primaryContainer else Color.Transparent)
      .border(1.dp, scheme.outline, shape)
      .then(interaction)
      .padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label,
      color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
    )
  }
}

/**
 * [text] with the protected [code] ranges (code, commands, URLs, identifiers kept byte for byte)
 * set as inline code: monospace [codeSize] on `code-bg`, in [codeFg]. Kept glossary terms are plain
 * text like the rest of the result (owner's decision, #319).
 */
internal fun withInlineCode(
  text: String,
  colors: DevCaptionColors,
  code: List<IntRange> = emptyList(),
  codeFg: Color = Color.Unspecified,
  codeSize: TextUnit = 12.sp,
): AnnotatedString = buildAnnotatedString {
  append(text)
  val codeStyle =
    SpanStyle(
      fontFamily = FontFamily.Monospace,
      fontSize = codeSize,
      background = colors.codeBg,
      color = codeFg,
    )
  for (r in code) {
    if (r.first in 0..r.last && r.last < text.length) addStyle(codeStyle, r.first, r.last + 1)
  }
}

/** "Hôm nay: N lượt", "Còn M" and how much of the daily limit is used. */
@Composable
internal fun UsageBar(
  usage: UsageToday,
  modifier: Modifier = Modifier,
  progress: Float = usage.calls.toFloat() / (usage.calls + usage.remaining).coerceAtLeast(1),
) {
  val colors = LocalDevCaptionColors.current
  val muted = MaterialTheme.colorScheme.onSurfaceVariant
  val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal)
  Column(
    modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("translate_usage"),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        stringResource(R.string.usage_today, usage.calls),
        Modifier.weight(1f),
        style = style,
        color = muted,
      )
      Text(stringResource(R.string.usage_remaining, usage.remaining), style = style, color = muted)
    }
    Box(
      Modifier.fillMaxWidth()
        .height(4.dp)
        .testTag("translate_usage_progress")
        .progressSemantics(progress)
        .clip(RoundedCornerShape(2.dp))
        .drawBehind {
          drawRect(colors.divider)
          val used = Size(size.width * progress, size.height)
          val (start, end) = cssGradientLine(100f, used)
          drawRoundRect(
            Brush.linearGradient(listOf(colors.gradStart, colors.gradEnd), start, end),
            size = used,
            cornerRadius = CornerRadius(2.dp.toPx()),
          )
        }
    )
  }
}
