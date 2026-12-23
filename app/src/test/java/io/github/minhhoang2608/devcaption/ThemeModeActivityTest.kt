package io.github.minhhoang2608.devcaption

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.minhhoang2608.devcaption.data.fake.FakeSettingsRepository
import io.github.minhhoang2608.devcaption.domain.ThemeMode
import io.github.minhhoang2608.devcaption.ui.theme.darkDevCaptionColors
import io.github.minhhoang2608.devcaption.ui.theme.lightDevCaptionColors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeModeActivityTest {
  @get:Rule val rule = createEmptyComposeRule()

  private val app: DevCaptionApp = ApplicationProvider.getApplicationContext()
  private val lightBg = lightDevCaptionColors().bgMid.toArgb()
  private val darkBg = darkDevCaptionColors().bgMid.toArgb()

  private fun store(mode: ThemeMode) = runBlocking {
    app.container.settingsRepository.setThemeMode(mode)
  }

  @After fun reset() = store(ThemeMode.AUTO)

  private fun MainActivity.windowBackground() = (window.decorView.background as ColorDrawable).color

  /** Dark icons, for a light background. */
  private fun MainActivity.darkStatusIcons() =
    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars

  /** The state right after onCreate, before any frame is drawn. */
  private fun created() = Robolectric.buildActivity(MainActivity::class.java).create().get()

  @Test
  fun storedDarkIsAppliedBeforeTheFirstFrame_onALightPhone() {
    store(ThemeMode.DARK)
    val activity = created()
    assertEquals(darkBg, activity.windowBackground())
    assertEquals(false, activity.darkStatusIcons())
  }

  @Test
  @Config(qualifiers = "night")
  fun storedLightIsAppliedBeforeTheFirstFrame_onADarkPhone() {
    store(ThemeMode.LIGHT)
    val activity = created()
    assertEquals(lightBg, activity.windowBackground())
    assertEquals(true, activity.darkStatusIcons())
  }

  @Test
  fun changingTheModeUpdatesTheBarsWithoutANewActivity() {
    ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
      lateinit var first: MainActivity
      scenario.onActivity {
        first = it
        assertEquals(lightBg, it.windowBackground())
        assertEquals(true, it.darkStatusIcons())
      }
      store(ThemeMode.DARK)
      rule.waitUntil(5_000) { first.windowBackground() == darkBg }
      scenario.onActivity {
        assertSame(first, it)
        assertEquals(false, it.darkStatusIcons())
      }
      assertEquals(Lifecycle.State.RESUMED, scenario.state)
    }
  }

  @Test
  fun e2eContainerKeepsTheModeOverARestart() {
    val first = AppContainer(app, isE2E = true).settingsRepository
    assertTrue(first is FakeSettingsRepository)
    assertEquals(ThemeMode.AUTO, first.themeModeNow())
    runBlocking { first.setThemeMode(ThemeMode.DARK) }
    val afterRestart = AppContainer(app, isE2E = true).settingsRepository
    assertEquals(ThemeMode.DARK, afterRestart.themeModeNow())
  }
}
