package io.github.minhhoang2608.devcaption.ui.processtext

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.DevCaptionApp
import io.github.minhhoang2608.devcaption.MainActivity
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionScheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProcessTextActivityTest {
  @get:Rule val rule = createEmptyComposeRule()

  private fun intent(text: CharSequence?) =
    Intent(ApplicationProvider.getApplicationContext(), ProcessTextActivity::class.java).apply {
      action = Intent.ACTION_PROCESS_TEXT
      type = "text/plain"
      if (text != null) putExtra(Intent.EXTRA_PROCESS_TEXT, text)
    }

  @Test
  fun manifestResolvesProcessTextWithAppLabel() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val pm = app.packageManager
    val found =
      pm.queryIntentActivities(Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain"), 0)
    val ours = found.single { it.activityInfo.name == ProcessTextActivity::class.java.name }
    assertEquals("DevCaption", ours.loadLabel(pm).toString())
  }

  @Test
  fun blankTextFinishesImmediately() {
    val activity = Robolectric.buildActivity(ProcessTextActivity::class.java, intent("  ")).setup()
    assertTrue(activity.get().isFinishing)
  }

  @Test
  fun missingTextFinishesImmediately() {
    val activity = Robolectric.buildActivity(ProcessTextActivity::class.java, intent(null)).setup()
    assertTrue(activity.get().isFinishing)
  }

  @Test
  fun openInAppStartsMainActivityAndFinishes() {
    val controller =
      Robolectric.buildActivity(ProcessTextActivity::class.java, intent("hello there")).setup()
    val activity = controller.get()
    val vm = androidx.lifecycle.ViewModelProvider(activity)[ProcessTextViewModel::class.java]
    vm.onOpenInApp()
    org.robolectric.shadows.ShadowLooper.idleMainLooper()
    val started = shadowOf(activity).nextStartedActivity
    assertEquals(MainActivity::class.java.name, started.component?.className)
    assertTrue(
      started.getStringExtra("io.github.minhhoang2608.devcaption.extra.INCOMING_TEXT") == null
    )
    assertTrue(activity.isFinishing)
  }

  @Test
  fun storedDarkModeIsUsedOnALightPhone() {
    val app = ApplicationProvider.getApplicationContext<DevCaptionApp>()
    val settings = app.container.settingsRepository
    runBlocking { settings.setThemeMode(ThemeMode.DARK) }
    try {
      ActivityScenario.launch<ProcessTextActivity>(intent("hello there")).use {
        val layouts = mutableListOf<TextLayoutResult>()
        rule
          .onNodeWithTag("processtext_source_text")
          .fetchSemanticsNode()
          .config[SemanticsActions.GetTextLayoutResult]
          .action!!
          .invoke(layouts)
        assertEquals(
          darkDevCaptionScheme().onSurfaceVariant,
          layouts.single().layoutInput.style.color,
        )
      }
    } finally {
      runBlocking { settings.setThemeMode(ThemeMode.AUTO) }
    }
  }
}
