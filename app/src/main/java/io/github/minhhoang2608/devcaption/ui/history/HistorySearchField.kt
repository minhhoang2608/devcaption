package io.github.minhhoang2608.devcaption.ui.history

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.PillShape

/** The search pill of the Lịch sử tab and of a transcript. */
@Composable
internal fun HistorySearchField(
  query: String,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  hint: String = stringResource(R.string.history_search_hint),
) {
  val surface = LocalDevCaptionColors.current.surface
  TextField(
    value = query,
    onValueChange = onQueryChange,
    modifier = modifier.fillMaxWidth(),
    textStyle = MaterialTheme.typography.bodyMedium,
    placeholder = {
      Text(
        hint,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
    singleLine = true,
    shape = PillShape,
    colors =
      TextFieldDefaults.colors(
        focusedContainerColor = surface,
        unfocusedContainerColor = surface,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
      ),
  )
}
