package io.github.minhhoang2608.devcaption.ui.keys

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyService

@Composable
fun NoKeyGuide(
  missing: Set<KeyService>,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val names = buildList {
    if (KeyService.OPENROUTER in missing) add(stringResource(R.string.no_key_service_openrouter))
    if (KeyService.DEEPGRAM in missing) add(stringResource(R.string.no_key_service_deepgram))
  }
  val service = names.joinToString(" + ")
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("screen_no_key")
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      stringResource(R.string.no_key_title, service),
      style = MaterialTheme.typography.titleLarge,
    )
    Text(stringResource(R.string.no_key_step_create, service))
    Text(stringResource(R.string.no_key_step_copy))
    Text(stringResource(R.string.no_key_step_paste))
    Button(
      onClick = onOpenSettings,
      modifier = Modifier.heightIn(min = 48.dp).testTag("no_key_open_settings"),
    ) {
      Text(stringResource(R.string.no_key_open_settings))
    }
  }
}
