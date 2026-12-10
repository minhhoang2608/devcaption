package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.Direction
import io.github.minhhoang2608.devcaption.domain.UsageToday
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

@Composable
internal fun ErrorBar(kind: TranslateErrorKind) {
  Text(
    text = stringResource(kind.message),
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onErrorContainer,
    modifier =
      Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.errorContainer)
        .padding(horizontal = 16.dp, vertical = 6.dp)
        .testTag("translate_error"),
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
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    LanguageChip(from, Modifier.weight(1f))
    TextButton(onClick = onSwap, modifier = Modifier.testTag("translate_swap")) {
      Text(stringResource(R.string.translate_swap_cd), style = MaterialTheme.typography.titleLarge)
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
    Text(label, style = MaterialTheme.typography.bodyMedium)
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
internal fun ResultBox(state: TranslateUiState, onCopy: () -> Unit) {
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
    Box(
      Modifier.fillMaxWidth()
        .heightIn(min = 96.dp)
        .background(colors.resultBg, RoundedCornerShape(10.dp))
        .border(1.dp, colors.resultOutline, RoundedCornerShape(10.dp))
        .padding(10.dp)
    ) {
      Text(state.result, modifier = Modifier.testTag("translate_result"))
    }
    if (state.result.isNotEmpty()) {
      AssistChip(
        onClick = onCopy,
        label = { Text(stringResource(R.string.translate_copy)) },
        border = BorderStroke(1.dp, colors.resultOutline),
        modifier = Modifier.testTag("translate_copy"),
      )
    }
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
      .semantics(mergeDescendants = true) { contentDescription = "$today · $remaining" }
      .testTag("translate_usage"),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(today, style = MaterialTheme.typography.labelMedium)
    Text(remaining, style = MaterialTheme.typography.labelMedium)
  }
}
