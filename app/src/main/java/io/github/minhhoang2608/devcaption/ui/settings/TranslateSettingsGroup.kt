package io.github.minhhoang2608.devcaption.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ModelListKind
import io.github.minhhoang2608.devcaption.domain.PackState
import io.github.minhhoang2608.devcaption.ui.nav.SettingsSubScreen
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Local time at which the daily cap starts again: 0:00 UTC, "7:00" in Vietnam. */
fun dailyResetTime(zone: ZoneId, now: Instant = Instant.now()): String =
  DateTimeFormatter.ofPattern("H:mm")
    .format(now.truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS).atZone(zone))

/** Group "Dịch": models, the daily cap, offline mode and pictures. */
@Composable
fun TranslateSettingsGroup(
  prefs: PrefsState,
  actions: PrefsActions,
  onOpen: (SettingsSubScreen) -> Unit,
) {
  SettingsGroup(stringResource(R.string.settings_group_translate)) {
    val models = prefs.selectedModels.size
    SettingsLinkRow(
      stringResource(R.string.pref_models_title),
      when (models) {
        0 -> null // not loaded yet
        1 -> stringResource(R.string.settings_models_count, 1)
        else -> stringResource(R.string.settings_models_fallback, models)
      },
      { onOpen(SettingsSubScreen.Models) },
      Modifier.testTag("settings_models"),
    )
    SettingsDivider()
    val resetTime = remember { dailyResetTime(ZoneId.systemDefault()) }
    SettingsExpandableRow(
      stringResource(R.string.settings_daily_cap),
      stringResource(R.string.settings_daily_cap_value, formatDailyCap(prefs.dailyCap), resetTime),
      Modifier.testTag("settings_daily_cap"),
    ) {
      DailyCapField(prefs, actions.onDailyCapInput)
    }
    SettingsDivider()
    SettingsSwitchRow(
      stringResource(R.string.pref_per_minute_limit),
      stringResource(
        if (prefs.perMinuteLimit) R.string.pref_per_minute_limit_on
        else R.string.pref_per_minute_limit_off
      ),
      prefs.perMinuteLimit,
      actions.onPerMinuteLimit,
      Modifier.testTag("pref_per_minute_limit"),
    )
    SettingsDivider()
    SettingsSwitchRow(
      stringResource(R.string.pref_offline_only),
      stringResource(R.string.pref_offline_only_subtitle),
      prefs.offlineOnly,
      actions.onOfflineOnly,
      Modifier.testTag("pref_offline_only"),
    )
    SettingsDivider()
    SettingsLinkRow(
      stringResource(R.string.pack_section_title),
      if (prefs.pack == PackState.Downloaded) stringResource(R.string.settings_pack_ready)
      else prefs.pack.text(),
      { onOpen(SettingsSubScreen.OfflinePack) },
      Modifier.testTag("settings_pack"),
    )
    SettingsDivider()
    SettingsSwitchRow(
      stringResource(R.string.pref_vision_ai),
      stringResource(R.string.pref_vision_ai_subtitle),
      prefs.visionAi,
      actions.onVisionAi,
      Modifier.testTag("pref_vision_ai"),
    )
    SettingsDivider()
    SettingsLinkRow(
      stringResource(R.string.pref_vision_models_title),
      stringResource(R.string.settings_models_count, prefs.models(ModelListKind.VISION).size),
      { onOpen(SettingsSubScreen.VisionModels) },
      Modifier.testTag("settings_vision_models"),
    )
  }
}

@Composable
private fun DailyCapField(prefs: PrefsState, onInput: (String) -> Unit) {
  OutlinedTextField(
    value = prefs.dailyCapInput,
    onValueChange = onInput,
    label = { Text(stringResource(R.string.pref_daily_cap)) },
    singleLine = true,
    isError = prefs.dailyCapError,
    supportingText = {
      if (prefs.dailyCapError) {
        Text(
          stringResource(R.string.pref_daily_cap_error),
          modifier = Modifier.testTag("pref_daily_cap_error"),
        )
      } else {
        Text(stringResource(R.string.pref_daily_cap_helper))
      }
    },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    shape = MaterialTheme.shapes.small,
    modifier = Modifier.fillMaxWidth().testTag("pref_daily_cap"),
  )
}
