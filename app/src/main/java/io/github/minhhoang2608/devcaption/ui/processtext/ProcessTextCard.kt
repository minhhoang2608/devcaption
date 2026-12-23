package io.github.minhhoang2608.devcaption.ui.processtext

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.translate.ActionPill
import io.github.minhhoang2608.devcaption.ui.translate.WarningLine
import io.github.minhhoang2608.devcaption.ui.translate.withInlineCode

@Composable
fun ProcessTextCard(
  state: ProcessTextUiState,
  copied: Boolean,
  onCopy: () -> Unit,
  onOpenInApp: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalDevCaptionColors.current
  Surface(
    modifier.fillMaxWidth().testTag("processtext_card"),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 3.dp,
  ) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
        Text(
          state.source,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 6,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("processtext_source_text"),
        )
      }
      state.result?.source?.let {
        Text(
          it.label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("processtext_source"),
        )
      }
      state.result?.warning?.let { WarningLine(it) }
      Box(
        Modifier.fillMaxWidth()
          .heightIn(min = 64.dp, max = 240.dp)
          .background(colors.surface, RoundedCornerShape(10.dp))
          .border(0.dp, Color.Transparent, RoundedCornerShape(10.dp))
          .padding(10.dp)
      ) {
        when {
          state.loading ->
            CircularProgressIndicator(
              Modifier.size(24.dp).testTag("processtext_loading"),
              strokeWidth = 2.dp,
            )
          state.error != null ->
            Text(
              stringResource(state.error.message),
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.testTag("processtext_error"),
            )
          else -> {
            val text = state.result?.text.orEmpty()
            val code = remember(text) { ProtectedSegments.protectedRanges(text) }
            Text(
              withInlineCode(text, colors, code, MaterialTheme.colorScheme.onSurface),
              style = MaterialTheme.typography.bodyMedium,
              modifier =
                Modifier.verticalScroll(rememberScrollState()).testTag("processtext_result"),
            )
          }
        }
      }
      if (copied) {
        Text(
          stringResource(R.string.translate_copied),
          style = MaterialTheme.typography.labelMedium,
          modifier = Modifier.testTag("processtext_copied"),
        )
      }
      // Same outlined pills as the Dịch result row (the design maps this card to it).
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (state.result != null) {
          ActionPill(
            stringResource(R.string.translate_copy),
            "processtext_copy",
            Modifier.clickable(role = Role.Button, onClick = onCopy),
          )
        }
        ActionPill(
          stringResource(R.string.processtext_open_in_app),
          "processtext_open",
          Modifier.clickable(role = Role.Button, onClick = onOpenInApp),
        )
      }
    }
  }
}
