package io.github.minhhoang2608.devcaption.ui.translate

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.TextEngine
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape
import io.github.minhhoang2608.devcaption.ui.theme.cssGradientLine
import kotlinx.coroutines.launch

private val OptionShape = RoundedCornerShape(20.dp)

/** The source chip of the Dịch top bar. It opens [EngineSheet]. */
@Composable
internal fun EngineChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val scheme = MaterialTheme.colorScheme
  Box(
    modifier
      .testTag("top_chip_translate")
      .clip(PillShape)
      .clickable(
        onClickLabel = stringResource(R.string.translate_engine_label),
        role = Role.Button,
        onClick = onClick,
      )
      .heightIn(min = 48.dp)
      .padding(horizontal = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      // Leaves room for the title when the font is large.
      Modifier.widthIn(max = 160.dp)
        .background(scheme.primaryContainer, PillShape)
        .padding(start = 12.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        label,
        Modifier.weight(1f, fill = false).testTag("top_chip_translate_label"),
        style = MaterialTheme.typography.labelMedium,
        color = scheme.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        painterResource(R.drawable.ic_arrow_down),
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = scheme.onPrimaryContainer,
      )
    }
  }
}

/**
 * "Dịch bằng" (mockup `TranslateEngineSheet`). A pick is applied at once and closes the sheet.
 * [offlineOnly] ("Chỉ dùng offline" in Cài đặt) keeps ML Kit and disables OpenRouter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EngineSheet(
  engine: TextEngine,
  offlineOnly: Boolean,
  callsLeft: Int,
  onPick: (TextEngine) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  fun pick(picked: TextEngine) {
    onPick(picked)
    scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
  }
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, dragHandle = null) {
    Column(
      Modifier.fillMaxWidth()
        // The sheet is its own window: the shell's resource-id export does not reach it.
        .semantics { testTagsAsResourceId = true }
        .testTag("translate_engine_sheet")
        .verticalScroll(rememberScrollState())
        .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 24.dp)
        .selectableGroup(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        stringResource(R.string.translate_engine_label),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
      )
      EngineOption(
        stringResource(R.string.translate_engine_openrouter),
        stringResource(R.string.translate_engine_openrouter_info, callsLeft),
        selected = engine == TextEngine.OPENROUTER,
        enabled = !offlineOnly,
        onClick = { pick(TextEngine.OPENROUTER) },
        modifier = Modifier.testTag("translate_engine_openrouter"),
      )
      EngineOption(
        stringResource(R.string.translate_engine_mlkit),
        stringResource(R.string.translate_engine_mlkit_info),
        selected = engine == TextEngine.MLKIT,
        enabled = true,
        onClick = { pick(TextEngine.MLKIT) },
        modifier = Modifier.testTag("translate_engine_mlkit"),
      )
    }
  }
}

@Composable
private fun EngineOption(
  name: String,
  info: String,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier,
) {
  val colors = LocalDevCaptionColors.current
  val scheme = MaterialTheme.colorScheme
  Row(
    modifier
      .fillMaxWidth()
      .alpha(if (enabled) 1f else DISABLED_ALPHA)
      .clip(OptionShape)
      .drawBehind {
        if (selected) {
          val (start, end) = cssGradientLine(100f, size)
          drawRect(
            Brush.linearGradient(
              listOf(scheme.primaryContainer, colors.containerAlt),
              start = start,
              end = end,
            )
          )
        } else drawRect(colors.codeBg)
      }
      .selectable(
        selected = selected,
        enabled = enabled,
        role = Role.RadioButton,
        onClick = onClick,
      )
      .heightIn(min = 68.dp)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        name,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        color = scheme.onSurface,
      )
      Text(
        info,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Normal,
        color = scheme.onSurface,
      )
    }
    if (selected) {
      Icon(
        painterResource(R.drawable.ic_check),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = scheme.onSurface,
      )
    }
  }
}
