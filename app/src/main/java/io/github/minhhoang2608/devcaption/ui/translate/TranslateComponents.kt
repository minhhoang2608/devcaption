package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import io.github.minhhoang2608.devcaption.domain.TermSpan
import io.github.minhhoang2608.devcaption.domain.TranslateWarning
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

@Composable
internal fun ErrorBar(kind: TranslateErrorKind, onDismiss: () -> Unit, onOpenSettings: () -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .background(MaterialTheme.colorScheme.errorContainer)
      .clickable(onClick = onDismiss)
      .padding(horizontal = 16.dp, vertical = 6.dp)
      .testTag("translate_error"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(kind.message),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onErrorContainer,
      modifier = Modifier.weight(1f),
    )
    if (kind == TranslateErrorKind.PACK_MISSING) {
      TextButton(
        onClick = onOpenSettings,
        modifier = Modifier.testTag("translate_error_settings"),
      ) {
        Text(stringResource(R.string.action_settings))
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
        .background(colors.resultBg, RoundedCornerShape(10.dp))
        .border(1.dp, colors.resultOutline, RoundedCornerShape(10.dp))
        .padding(10.dp)
    ) {
      val code = remember(state.result) { ProtectedSegments.protectedRanges(state.result) }
      Text(
        highlighted(
          state.result,
          state.highlights,
          colors,
          code,
          MaterialTheme.colorScheme.onSurface,
        ),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag("translate_result"),
      )
    }
    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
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
 * [text] with glossary [spans] highlighted and the protected [code] ranges (code, commands, URLs,
 * identifiers kept byte for byte) set as inline code: monospace 12sp on `code-bg`, in [codeFg].
 * Terms are applied last, so they win where both overlap.
 */
internal fun highlighted(
  text: String,
  spans: List<TermSpan>,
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
  val style =
    SpanStyle(background = colors.termBg, color = colors.termFg, fontWeight = FontWeight.SemiBold)
  for (s in spans) {
    if (s.start in 0 until s.end && s.end <= text.length) addStyle(style, s.start, s.end)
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
