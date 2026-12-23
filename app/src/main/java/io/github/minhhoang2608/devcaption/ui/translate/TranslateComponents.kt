package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.BannerAction
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.ErrorBanner
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

@Composable
internal fun ErrorBar(kind: TranslateErrorKind, onDismiss: () -> Unit, onOpenSettings: () -> Unit) {
  ErrorBanner(
    stringResource(kind.message),
    modifier = Modifier.clickable(onClick = onDismiss).testTag("translate_error"),
    action =
      if (kind == TranslateErrorKind.PACK_MISSING)
        BannerAction(
          stringResource(R.string.action_settings),
          "translate_error_settings",
          onOpenSettings,
        )
      else null,
  )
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
  val swapLabel = stringResource(R.string.translate_swap)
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
        .semantics { contentDescription = swapLabel }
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EngineSelector(engine: TextEngine, locked: Boolean, onChange: (TextEngine) -> Unit) {
  // Wraps, so a large font moves a pill to the next line instead of cutting it.
  FlowRow(
    Modifier.fillMaxWidth().selectableGroup().testTag("translate_engine"),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      stringResource(R.string.translate_engine_label),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.align(Alignment.CenterVertically),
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

private const val DISABLED_ALPHA = 0.38f

@Composable
internal fun InputField(
  state: TranslateUiState,
  onInputChange: (String) -> Unit,
  onTranslate: () -> Unit,
) {
  OutlinedTextField(
    value = state.input,
    onValueChange = onInputChange,
    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).testTag("translate_input"),
    textStyle = MaterialTheme.typography.bodyMedium,
    shape = RoundedCornerShape(10.dp),
  )
  Button(
    onClick = onTranslate,
    enabled = state.canTranslate,
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("translate_button"),
  ) {
    if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    else Text(stringResource(R.string.translate_button))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResultBox(
  state: TranslateUiState,
  onCopy: () -> Unit,
  onToggleFavorite: () -> Unit,
  onKeepTermsChange: (Boolean) -> Unit,
) {
  val colors = LocalDevCaptionColors.current
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    state.source?.let {
      Text(
        it.label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("translate_source"),
      )
    }
    state.warning?.let { WarningLine(it) }
    Box(
      Modifier.fillMaxWidth()
        .heightIn(min = 96.dp)
        .background(colors.surface, RoundedCornerShape(10.dp))
        .border(0.dp, Color.Transparent, RoundedCornerShape(10.dp))
        .padding(10.dp)
    ) {
      val code = remember(state.result) { ProtectedSegments.protectedRanges(state.result) }
      Text(
        withInlineCode(state.result, colors, code, MaterialTheme.colorScheme.onSurface),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag("translate_result"),
      )
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      if (state.result.isNotEmpty()) {
        ActionPill(
          stringResource(R.string.translate_copy),
          "translate_copy",
          Modifier.clickable(role = Role.Button, onClick = onCopy),
        )
        ActionPill(
          stringResource(R.string.history_favorite),
          "translate_favorite",
          Modifier.toggleable(
            value = state.favorite,
            enabled = state.historyId != null,
            role = Role.Checkbox,
            onValueChange = { onToggleFavorite() },
          ),
          selected = state.favorite,
        )
      }
      KeepTermsToggle(state.keepTerms, onKeepTermsChange)
    }
  }
}

@Composable
internal fun KeepTermsToggle(
  keepTerms: Boolean,
  onChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val label =
    stringResource(
      if (keepTerms) R.string.translate_keep_terms_on else R.string.translate_keep_terms_off
    )
  ActionPill(
    label,
    "translate_keep_terms",
    Modifier.toggleable(value = keepTerms, role = Role.Switch, onValueChange = onChange),
    modifier,
  )
}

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
 * set as inline code: monospace 12sp on `code-bg`, in [codeFg]. Kept glossary terms are plain text
 * like the rest of the result (owner's decision, #319).
 */
internal fun withInlineCode(
  text: String,
  colors: DevCaptionColors,
  code: List<IntRange> = emptyList(),
  codeFg: Color = Color.Unspecified,
): AnnotatedString = buildAnnotatedString {
  append(text)
  val codeStyle =
    SpanStyle(
      fontFamily = FontFamily.Monospace,
      fontSize = 12.sp,
      background = colors.codeBg,
      color = codeFg,
    )
  for (r in code) {
    if (r.first in 0..r.last && r.last < text.length) addStyle(codeStyle, r.first, r.last + 1)
  }
}

@Composable
internal fun UsageBar(usage: UsageToday, modifier: Modifier = Modifier) {
  val today = stringResource(R.string.usage_today, usage.calls)
  val remaining = stringResource(R.string.usage_remaining, usage.remaining)
  Row(
    modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
      .padding(horizontal = 10.dp, vertical = 6.dp)
      .semantics(mergeDescendants = true) {}
      .testTag("translate_usage"),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(today, style = MaterialTheme.typography.labelMedium)
    Text(remaining, style = MaterialTheme.typography.labelMedium)
  }
}
