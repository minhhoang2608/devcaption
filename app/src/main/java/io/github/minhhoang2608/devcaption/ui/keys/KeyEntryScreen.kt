package io.github.minhhoang2608.devcaption.ui.keys

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.KeyService
import io.github.minhhoang2608.devcaption.ui.components.GradientPillButton
import io.github.minhhoang2608.devcaption.ui.components.IconPillButton
import io.github.minhhoang2608.devcaption.ui.nav.LocalShellBottomInset
import io.github.minhhoang2608.devcaption.ui.theme.LocalDevCaptionColors

private class KeyPage(
  @StringRes val title: Int,
  @StringRes val service: Int,
  val url: String,
  /** The account line; null for the shared "Tạo tài khoản %1$s miễn phí". */
  @StringRes val account: Int? = null,
)

/** Only the services a tab can't work without. */
private val KeyPages =
  mapOf(
    KeyService.OPENROUTER to
      KeyPage(
        R.string.key_entry_title_openrouter,
        R.string.no_key_service_openrouter,
        "https://openrouter.ai/keys",
      ),
    KeyService.DEEPGRAM to
      KeyPage(
        R.string.key_entry_title_deepgram,
        R.string.no_key_service_deepgram,
        "https://console.deepgram.com/",
      ),
    KeyService.SONIOX to
      KeyPage(
        R.string.key_entry_title_soniox,
        R.string.settings_soniox,
        "https://console.soniox.com/",
        R.string.key_entry_account_soniox,
      ),
  )

/** Asks for the missing key of [service] right on its tab (mockups NoKeyTranslate, NoKeyLive). */
@Composable
internal fun KeyEntryScreen(
  service: KeyService,
  input: String,
  onInputChange: (String) -> Unit,
  onSave: () -> Unit,
  modifier: Modifier = Modifier,
  saving: Boolean = false,
  error: String? = null,
) {
  val page = KeyPages.getValue(service)
  Column(
    modifier
      .fillMaxSize()
      .testTag("screen_no_key")
      .imePadding()
      .verticalScroll(rememberScrollState())
      .padding(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = 16.dp + LocalShellBottomInset.current,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(
      Modifier.padding(start = 6.dp, end = 6.dp, top = 16.dp, bottom = 4.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        stringResource(page.title),
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 30.sp),
        modifier = Modifier.semantics { heading() },
      )
      Text(
        stringResource(R.string.key_entry_private),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    KeyEntryCard(page, input, onInputChange, onSave, saving, error)
  }
}

@Composable
private fun KeyEntryCard(
  page: KeyPage,
  input: String,
  onInputChange: (String) -> Unit,
  onSave: () -> Unit,
  saving: Boolean,
  error: String?,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val name = stringResource(page.service)
  // Also closes the keyboard, so the answer below the field is in view.
  val save = {
    focusManager.clearFocus()
    onSave()
  }
  Column(
    Modifier.fillMaxWidth()
      .background(LocalDevCaptionColors.current.surface, MaterialTheme.shapes.medium)
      .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column {
      Text(
        page.account?.let { stringResource(it) }
          ?: stringResource(R.string.key_entry_account, name),
        style = MaterialTheme.typography.bodyLarge,
      )
      Text(
        stringResource(R.string.key_entry_steps),
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    IconPillButton(
      stringResource(R.string.key_entry_open_page, name),
      R.drawable.ic_arrow_forward,
      onClick = { context.openPage(page.url) },
      modifier = Modifier.fillMaxWidth().testTag("key_entry_open_page"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      KeyField(input, onInputChange, save, saving, error)
      if (error != null)
        Text(
          error,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
          modifier =
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("key_entry_error"),
        )
    }
    GradientPillButton(
      stringResource(R.string.key_entry_save),
      onClick = save,
      enabled = !saving,
      modifier = Modifier.fillMaxWidth().testTag("key_entry_save"),
    )
  }
}

@Composable
private fun KeyField(
  input: String,
  onInputChange: (String) -> Unit,
  onSave: () -> Unit,
  saving: Boolean,
  error: String?,
) {
  val label = stringResource(R.string.key_entry_label)
  Text(label, style = MaterialTheme.typography.bodyLarge)
  OutlinedTextField(
    value = input,
    onValueChange = onInputChange,
    readOnly = saving,
    isError = error != null,
    placeholder = { Text(stringResource(R.string.settings_key_placeholder)) },
    trailingIcon =
      if (saving) {
        {
          CircularProgressIndicator(
            Modifier.size(20.dp).testTag("key_entry_progress"),
            strokeWidth = 2.dp,
          )
        }
      } else null,
    singleLine = true,
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions =
      KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { onSave() }),
    shape = MaterialTheme.shapes.small,
    modifier =
      Modifier.fillMaxWidth()
        .semantics {
          contentDescription = label
          if (error != null) this.error(error)
        }
        .testTag("key_entry_input"),
  )
}

private fun Context.openPage(url: String) {
  try {
    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
  } catch (e: ActivityNotFoundException) {
    // No browser on this phone: the key can still be typed here.
  }
}
