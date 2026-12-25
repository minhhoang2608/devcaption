package io.github.minhhoang2608.devcaption.ui.history

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.SummaryFailure
import io.github.minhhoang2608.devcaption.domain.SummaryLine
import io.github.minhhoang2608.devcaption.domain.SummaryMarkdown
import io.github.minhhoang2608.devcaption.ui.theme.CodeTextStyle

/** The short Vietnamese reason shown when a summary failed; null (unknown) reads as an error. */
@StringRes
fun SummaryFailure?.messageRes(): Int =
  when (this) {
    SummaryFailure.NO_KEY -> R.string.summary_failed_no_key
    SummaryFailure.NO_NETWORK -> R.string.summary_failed_no_network
    SummaryFailure.NO_CALLS_LEFT -> R.string.summary_failed_no_calls
    SummaryFailure.PARTIAL -> R.string.summary_failed_partial
    SummaryFailure.API_ERROR,
    null -> R.string.summary_failed_error
  }

/** The summary as headings and list rows; the Markdown markers are read, never shown. */
@Composable
fun SummaryBody(text: String, color: Color, modifier: Modifier = Modifier) {
  val lines = remember(text) { SummaryMarkdown.parse(text) }
  val body = MaterialTheme.typography.bodyMedium
  Column(
    modifier.semantics(mergeDescendants = true) {},
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    for (line in lines) {
      when (line) {
        is SummaryLine.Heading ->
          Text(
            line.text,
            style = MaterialTheme.typography.titleSmall,
            color = color,
            modifier = Modifier.padding(top = 6.dp).semantics { heading() },
          )
        is SummaryLine.Bullet -> Item("•", line.text, color)
        is SummaryLine.Numbered -> Item("${line.number}.", line.text, color)
        is SummaryLine.Paragraph -> Text(line.text, style = body, color = color)
        is SummaryLine.Code -> Text(line.text, style = CodeTextStyle, color = color)
      }
    }
  }
}

@Composable
private fun Item(marker: String, text: String, color: Color) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(marker, style = MaterialTheme.typography.bodyMedium, color = color)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
  }
}
