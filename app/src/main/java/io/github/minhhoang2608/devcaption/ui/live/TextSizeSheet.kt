package io.github.minhhoang2608.devcaption.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.components.CaptionSizeSample
import io.github.minhhoang2608.devcaption.ui.components.CaptionSizeSlider

/** "Cỡ chữ phụ đề" (mockup LiveTextSize). Every slider step applies to the captions behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TextSizeSheet(
  viSp: Int,
  enSp: Int,
  onCaptionSize: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    modifier = Modifier.statusBarsPadding(),
    // Half open, the sheet would hide the slider.
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    dragHandle = null,
    contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
  ) {
    TextSizeContent(viSp, enSp, onCaptionSize)
  }
}

@Composable
internal fun TextSizeContent(viSp: Int, enSp: Int, onCaptionSize: (Int) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  Column(
    Modifier.fillMaxWidth()
      // The sheet is its own window: the shell's resource-id export does not reach it.
      .semantics { testTagsAsResourceId = true }
      .testTag("live_text_size_sheet")
      .verticalScroll(rememberScrollState())
      .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      stringResource(R.string.pref_caption_title),
      style = MaterialTheme.typography.titleLarge,
      color = scheme.onSurface,
      modifier = Modifier.semantics { heading() },
    )
    CaptionSizeSample(viSp, enSp, gap = 14.dp)
    CaptionSizeSlider(viSp, enSp, onCaptionSize, tag = "live_text_size_slider")
    Text(
      stringResource(R.string.live_text_size_value, viSp, enSp),
      modifier = Modifier.padding(horizontal = 6.dp).testTag("live_text_size_value"),
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
      color = scheme.onSurfaceVariant,
    )
  }
}
