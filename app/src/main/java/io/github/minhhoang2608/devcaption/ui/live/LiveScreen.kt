package io.github.minhhoang2608.devcaption.ui.live

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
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
import io.github.minhhoang2608.devcaption.ui.components.EmptyState
import io.github.minhhoang2608.devcaption.ui.theme.BannerAction
import io.github.minhhoang2608.devcaption.ui.theme.ErrorBanner

@Composable
fun LiveRoute(
  onOpenSettings: () -> Unit,
  onOpenSession: (Long) -> Unit,
  modifier: Modifier = Modifier,
  onMinimise: () -> Unit = {},
) {
  val context = LocalContext.current
  val app = context.applicationContext as DevCaptionApp
  val mic = app.container.micPermission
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
        LiveEvent.RequestNotificationPermission ->
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
      }
    }
  }
  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      vm.onNotificationPermissionResult(it)
    }
  LifecycleResumeEffect(vm) {
    vm.onVisibilityChanged(true)
    onPauseOrDispose { vm.onVisibilityChanged(false) }
  }
  // Stopped, not paused: a change before the end of the exit animation would be seen.
  LifecycleStartEffect(vm) { onStopOrDispose { vm.onScreenHidden() } }
  val view = LocalView.current
  DisposableEffect(state.keepScreenOn) {
    view.keepScreenOn = state.keepScreenOn
    onDispose { view.keepScreenOn = false }
  }
  LiveScreen(
    state = state,
    onStartStop = { vm.onStartStop(mic.isGranted()) },
    onOpenSettings = onOpenSettings,
    onContinue = { vm.onContinue(it, mic.isGranted()) },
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
    onHiddenEdited = vm::onHiddenEdited,
    onCaptionSize = vm::onCaptionSize,
    onMinimise = onMinimise,
    onResume = vm::onResume,
    // Read only inside the level ring, so a new level recomposes the ring alone.
    audioLevel = { level },
    onNotificationEnable = { context.startActivity(notificationSettingsIntent(context)) },
    onNotificationNeverRemind = vm::onNotificationNeverRemind,
    onNotificationClose = vm::onNotificationBannerDismiss,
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

/** The system notification settings page of this app. */
fun notificationSettingsIntent(context: Context): Intent =
  Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

@Composable
fun LiveScreen(
  state: LiveUiState,
  onStartStop: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenSystemSettings: () -> Unit,
  modifier: Modifier = Modifier,
  onSelfSpeaking: (Boolean) -> Unit = {},
  onSpeakerEdited: (Int, String, Boolean) -> Unit = { _, _, _ -> },
  onHiddenEdited: (Int, Int, String, Boolean) -> Unit = { _, _, _, _ -> },
  audioLevel: () -> Float = { 0f },
  onContinue: (Long) -> Unit = {},
  onFix: (ReadinessFix) -> Unit = {},
  onRenameSession: (Long, String) -> Unit = { _, _ -> },
  onSavedSessionClosed: () -> Unit = {},
  onOpenSession: (Long) -> Unit = {},
  onCaptionSize: (Int) -> Unit = {},
  onMinimise: () -> Unit = {},
  onResume: () -> Unit = {},
  onNotificationEnable: () -> Unit = {},
  onNotificationNeverRemind: () -> Unit = {},
  onNotificationClose: () -> Unit = {},
) {
  var editing by rememberSaveable { mutableStateOf<Int?>(null) }
  // [speakerIndex, connection] of a "Câu của tôi đã ẩn" row; Hidden itself is not saveable.
  var editingHidden by rememberSaveable { mutableStateOf<IntArray?>(null) }
  editingHidden?.let { (index, connection) ->
    SpeakerEditDialog(
      index,
      state.speakers,
      { editingHidden = null },
      { i, name, me -> onHiddenEdited(i, connection, name, me) },
      initialMeOverride = true,
    )
  }
  editing?.let { SpeakerEditDialog(it, state.speakers, { editing = null }, onSpeakerEdited) }
  state.savedSession
    ?.takeIf { state.showSavedSession }
    ?.let {
      SavedSessionSheet(
        it,
        onRenameSession,
        onContinue,
        onOpenSession,
        onSavedSessionClosed,
        summary = state.savedSummary,
      )
    }
  val running = state.listen != ListenState.Idle
  Column(modifier.fillMaxSize().testTag("screen_live")) {
    if (running) LiveHeader(state, onMinimise, onResume = onResume)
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
    if (running && state.showNotificationBanner) {
      ErrorBanner(
        stringResource(R.string.live_notif_off_text),
        modifier = Modifier.testTag("live_notif_banner"),
        action =
          BannerAction(
            stringResource(R.string.live_notif_off_enable),
            "live_notif_enable",
            onNotificationEnable,
          ),
        secondaryAction =
          BannerAction(
            stringResource(R.string.live_notif_off_never),
            "live_notif_never",
            onNotificationNeverRemind,
          ),
        onClose = onNotificationClose,
        closeDescription = stringResource(R.string.live_notif_off_close),
        closeTag = "live_notif_close",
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
          onHiddenClick = { editingHidden = intArrayOf(it.speakerIndex, it.connection) },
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
      state.micDenied -> MicPermissionScreen(onOpenSystemSettings, content)
      state.showNoCredit ->
        EmptyState(
          R.drawable.ic_tab_live,
          stringResource(R.string.live_no_credit_title),
          stringResource(R.string.live_no_credit_body),
          content.testTag("live_no_credit"),
        )
      else -> LiveIdleScreen(state, onStartStop, onFix, onContinue, content)
    }
  }
}

@Composable
private fun SpeakerEditDialog(
  index: Int,
  speakers: Map<Int, SpeakerInfo>,
  onDismiss: () -> Unit,
  onSave: (Int, String, Boolean) -> Unit,
  initialMeOverride: Boolean? = null,
) {
  val info = speakers[index]
  val label = info?.name ?: SpeakerLabels(stringResource(R.string.live_speaker_label)).label(index)
  SpeakerDialog(
    currentLabel = label,
    initialName = info?.name.orEmpty(),
    initialMe = initialMeOverride ?: info?.isMe ?: false,
    onDismiss = onDismiss,
    onSave = { name, me ->
      onSave(index, name, me)
      onDismiss()
    },
  )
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
