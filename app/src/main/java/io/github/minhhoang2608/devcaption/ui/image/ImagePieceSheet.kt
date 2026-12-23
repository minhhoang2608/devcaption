package io.github.minhhoang2608.devcaption.ui.image

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ProtectedSegments
import io.github.minhhoang2608.devcaption.domain.image.ImageBlock
import io.github.minhhoang2608.devcaption.ui.components.IconPillButton
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.translate.withInlineCode
import kotlinx.coroutines.launch

/** Translation and original of the piece that was tapped (mockup `ImageOriginalSheet`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImagePieceSheet(block: ImageBlock, onCopy: () -> Unit, onClose: () -> Unit) {
  // Opens in full, so the button shows without a second swipe.
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) {
    ImagePieceContent(
      block,
      onCopy = {
        onCopy()
        // "Đã sao chép" shows on the screen behind the sheet.
        scope.launch { sheet.hide() }.invokeOnCompletion { onClose() }
      },
    )
  }
}

@Composable
internal fun ImagePieceContent(block: ImageBlock, onCopy: () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val typography = MaterialTheme.typography
  val haptics = LocalHapticFeedback.current
  Column(
    Modifier.fillMaxWidth()
      // The sheet is its own window: the shell's resource-id export does not reach it.
      .semantics { testTagsAsResourceId = true }
      .verticalScroll(rememberScrollState())
      .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
      .testTag("image_piece_pair"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    block.message?.let { message ->
      Text(
        listOfNotNull(message.sender, message.timeLine?.text).joinToString(", "),
        Modifier.semantics { heading() }.testTag("image_piece_title"),
        style = typography.titleLarge,
        color = scheme.onSurface,
      )
    }
    CodeAwareText(
      block.translation ?: block.text,
      typography.bodyLarge.copy(
        fontSize = 17.sp,
        lineHeight = 24.65.sp,
        fontWeight = FontWeight.Medium,
      ),
      scheme.onSurface,
      Modifier.testTag("image_piece_translation"),
    )
    CodeAwareText(
      block.text,
      typography.bodyMedium,
      scheme.onSurfaceVariant,
      Modifier.testTag("image_piece_original"),
    )
    IconPillButton(
      stringResource(R.string.image_piece_copy),
      R.drawable.ic_copy,
      onClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onCopy()
      },
      modifier = Modifier.fillMaxWidth().testTag("image_piece_copy"),
    )
  }
}

/** Text with its code, URLs and identifiers marked as inline code. */
@Composable
internal fun CodeAwareText(
  text: String,
  style: TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val code = remember(text) { ProtectedSegments.protectedRanges(text) }
  Text(
    withInlineCode(text, LocalDevCaptionColors.current, code, color, codeSize = 0.88.em),
    modifier,
    color = color,
    style = style,
  )
}
