package io.github.minhhoang2608.devcaption.ui.live

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.R
import io.github.minhhoang2608.devcaption.domain.ActiveSpeechEngine
import io.github.minhhoang2608.devcaption.domain.ListenState
import io.github.minhhoang2608.devcaption.domain.ReadinessFix
import io.github.minhhoang2608.devcaption.domain.SpeakerInfo
import io.github.minhhoang2608.devcaption.domain.SpeakerLabels
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailable
import io.github.minhhoang2608.devcaption.domain.SpeechUnavailableCause
import io.github.minhhoang2608.devcaption.ui.theme.BannerAction
import io.github.minhhoang2608.devcaption.ui.theme.ErrorBanner

private fun Context.hasMicPermission() =
  ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
    PackageManager.PERMISSION_GRANTED

@Composable
fun LiveRoute(
  onOpenSettings: () -> Unit,
  onOpenSession: (Long) -> Unit,
  modifier: Modifier = Modifier,
  onMinimise: () -> Unit = {},
) {
  val context = LocalContext.current
  val app = context.applicationContext as DevCaptionApp
  val vm: LiveViewModel = viewModel(factory = LiveViewModel.factory(app.container))
  val state by vm.state.collectAsStateWithLifecycle()
  val level by vm.audioLevel.collectAsStateWithLifecycle()
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      vm.onPermissionResult(it)
    }
  LaunchedEffect(vm) {
    vm.events.collect { event ->
      when (event) {
        LiveEvent.RequestMicPermission -> launcher.launch(Manifest.permission.RECORD_AUDIO)
      }
    }
  }
  LifecycleResumeEffect(vm) {
    vm.onVisibilityChanged(true)
    vm.onPermissionChecked(context.hasMicPermission())
    onPauseOrDispose { vm.onVisibilityChanged(false) }
  }
  val view = LocalView.current
  DisposableEffect(state.keepScreenOn) {
    view.keepScreenOn = state.keepScreenOn
    onDispose { view.keepScreenOn = false }
  }
  LiveScreen(
    state = state,
    onStartStop = { vm.onStartStop(context.hasMicPermission()) },
    onOpenSettings = onOpenSettings,
    onContinue = { vm.onContinue(it, context.hasMicPermission()) },
    onFix = { fix ->
      when (fix) {
        ReadinessFix.MicPermission -> vm.onFixMic()
        is ReadinessFix.KeyScreen -> onOpenSettings()
      }
    },
    onRenameSession = vm::onRenameSession,
    onSavedSessionClosed = vm::onSavedSessionClosed,
    onOpenSession = {
      vm.onSavedSessionClosed()
      onOpenSession(it)
    },
    onSelfSpeaking = vm::onSelfSpeaking,
    onSpeakerEdited = vm::onSpeakerEdited,
    onCaptionSize = vm::onCaptionSize,
    onMinimise = onMinimise,
    // Read only inside the level ring, so a new level recomposes the ring alone.
    audioLevel = { level },
    onOpenSystemSettings = {
      context.startActivity(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
          )
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
    },
    modifier = modifier,
  )
}

@Composable
fun LiveScreen(
  state: LiveUiState,
  onStartStop: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenSystemSettings: () -> Unit,
  modifier: Modifier = Modifier,
  onSelfSpeaking: (Boolean) -> Unit = {},
  onSpeakerEdited: (Int, String, Boolean) -> Unit = { _, _, _ -> },
  audioLevel: () -> Float = { 0f },
  onContinue: (Long) -> Unit = {},
  onFix: (ReadinessFix) -> Unit = {},
  onRenameSession: (Long, String) -> Unit = { _, _ -> },
  onSavedSessionClosed: () -> Unit = {},
  onOpenSession: (Long) -> Unit = {},
  onCaptionSize: (Int) -> Unit = {},
  onMinimise: () -> Unit = {},
) {
  var editing by rememberSaveable { mutableStateOf<Int?>(null) }
  editing?.let { SpeakerEditDialog(it, state.speakers, { editing = null }, onSpeakerEdited) }
  state.savedSession
    ?.takeIf { state.showSavedSession }
    ?.let {
      SavedSessionSheet(it, onRenameSession, onContinue, onOpenSession, onSavedSessionClosed)
    }
  val running = state.listen != ListenState.Idle
  Column(modifier.fillMaxSize().testTag("screen_live")) {
    if (running) LiveTopRow(state, onMinimise)
    state.speechError?.let { error ->
      ErrorBanner(
        speechErrorText(error),
        modifier = Modifier.testTag("live_speech_error"),
        textModifier = Modifier.testTag("live_speech_error_text"),
        action =
          BannerAction(
            stringResource(R.string.no_key_open_settings),
            "live_open_settings",
            onOpenSettings,
          ),
      )
    }
    if (state.showReconnectBar) {
      ErrorBanner(
        stringResource(R.string.live_reconnecting),
        modifier = Modifier.testTag("live_reconnect_bar"),
      )
    }
    val content = Modifier.weight(1f)
    when {
      running -> {
        // Kept here, so the sheet goes away with the session.
        var textSizeOpen by rememberSaveable { mutableStateOf(false) }
        LiveRunningContent(
          state,
          onStop = onStartStop,
          onTextSize = { textSizeOpen = true },
          onSelfSpeaking = onSelfSpeaking,
          onSpeakerClick = { editing = it },
          audioLevel = audioLevel,
          modifier = content,
        )
        if (textSizeOpen) {
          TextSizeSheet(
            state.captionSizeViSp,
            state.captionSizeEnSp,
            onCaptionSize,
            onDismiss = { textSizeOpen = false },
          )
        }
      }
      state.micDenied -> MicDenied(onOpenSystemSettings, content)
      else -> LiveIdleScreen(state, onStartStop, onFix, onContinue, content)
    }
  }
}

/** What to do when the microphone permission is missing. */
@Composable
private fun MicDenied(onOpenSystemSettings: () -> Unit, modifier: Modifier = Modifier) {
  Column(
    modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp)
      .testTag("live_mic_denied")
  ) {
    Text(stringResource(R.string.live_mic_title), fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text(
      stringResource(R.string.live_mic_body),
      fontSize = 14.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(16.dp))
    PillButton(
      stringResource(R.string.live_open_system_settings),
      MaterialTheme.colorScheme.primary,
      onOpenSystemSettings,
      Modifier.testTag("live_open_system_settings"),
    )
  }
}

@Composable
private fun SpeakerEditDialog(
  index: Int,
  speakers: Map<Int, SpeakerInfo>,
  onDismiss: () -> Unit,
  onSave: (Int, String, Boolean) -> Unit,
) {
  val info = speakers[index]
  val label = info?.name ?: SpeakerLabels(stringResource(R.string.live_speaker_label)).label(index)
  SpeakerDialog(
    currentLabel = label,
    initialName = info?.name.orEmpty(),
    initialMe = info?.isMe ?: false,
    onDismiss = onDismiss,
    onSave = { name, me ->
      onSave(index, name, me)
      onDismiss()
    },
  )
}

@Composable
private fun PillButton(text: String, fill: Color, onClick: () -> Unit, modifier: Modifier) {
  Button(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    shape = RoundedCornerShape(99.dp),
    colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = Color.White),
  ) {
    Text(text, fontWeight = FontWeight.Bold)
  }
}

@Composable
private fun speechErrorText(error: SpeechUnavailable): String {
  // Engine names are proper nouns, never translated.
  val name =
    when (error.engine) {
      ActiveSpeechEngine.DEEPGRAM -> "Deepgram"
      ActiveSpeechEngine.SONIOX -> "Soniox"
    }
  val res =
    when (error.cause) {
      SpeechUnavailableCause.NoKey -> R.string.live_speech_no_key
      SpeechUnavailableCause.Invalid -> R.string.live_speech_invalid
      SpeechUnavailableCause.OutOfCredit -> R.string.live_speech_out_of_credit
    }
  return stringResource(res, name)
}
