package io.github.minhhoang2608.devcaption.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.sp
import io.github.minhhoang2608.devcaption.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTextApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TypographyTest {
  @get:Rule val rule = createComposeRule()

  private val t = DevCaptionTypography

  private val headings =
    listOf(
      t.displayLarge,
      t.displayMedium,
      t.displaySmall,
      t.headlineLarge,
      t.headlineMedium,
      t.headlineSmall,
      t.titleLarge,
      t.titleMedium,
      t.titleSmall,
    )
  private val bodies = listOf(t.bodyLarge, t.bodyMedium, t.bodySmall)
  private val labels = listOf(t.labelLarge, t.labelMedium, t.labelSmall)

  @Test
  fun everyStyleSpecifiesSizeWeightAndFamily() {
    for (s in headings + bodies + labels) {
      assertTrue(s.fontSize.isSp)
      assertTrue(s.fontWeight != null)
      assertTrue(s.fontFamily != null)
    }
  }

  @Test
  fun titlesAreBoldHeadingFamilyWithReadmeSizes() {
    assertEquals(26.sp, t.headlineSmall.fontSize)
    assertEquals(20.sp, t.titleLarge.fontSize)
    for (s in headings) {
      assertEquals(FontWeight.Bold, s.fontWeight)
      assertEquals(HeadingFontFamily, s.fontFamily)
    }
  }

  @Test
  fun bodyAndLabelUseBodyFamilyAndSizes() {
    for (s in bodies + labels) assertEquals(BodyFontFamily, s.fontFamily)
    assertEquals(15.sp, t.bodyMedium.fontSize)
    assertEquals((15 * 1.45f).sp, t.bodyMedium.lineHeight)
    assertEquals(13.sp, t.bodySmall.fontSize)
  }

  @Test
  fun headingFamilyIsBundledBeVietnamPro() {
    val family = HeadingFontFamily as FontListFontFamily
    val fonts = family.fonts.map { it as ResourceFont }
    assertEquals(
      setOf(R.font.be_vietnam_pro_semibold, R.font.be_vietnam_pro_bold),
      fonts.map { it.resId }.toSet(),
    )
    assertEquals(setOf(600, 700), fonts.map { it.weight.weight }.toSet())
    for (f in fonts) assertEquals(FontLoadingStrategy.Blocking, f.loadingStrategy)
  }

  @Test
  fun bodyAndCodeDoNotUseBundledFamily() {
    for (s in bodies + labels) {
      assertNotEquals(HeadingFontFamily, s.fontFamily)
      assertEquals(FontFamily.SansSerif, s.fontFamily)
    }
    assertNotEquals(HeadingFontFamily, CodeTextStyle.fontFamily)
  }

  @Test
  fun darkThemeTitlesUseHeadingFamily() {
    rule.setContent {
      DevCaptionTheme(darkTheme = true) {
        Text("Cài đặt", style = MaterialTheme.typography.titleLarge)
      }
    }
    val out = mutableListOf<TextLayoutResult>()
    rule
      .onNodeWithText("Cài đặt")
      .fetchSemanticsNode()
      .config
      .getOrNull(SemanticsActions.GetTextLayoutResult)
      ?.action
      ?.invoke(out)
    assertEquals(HeadingFontFamily, out.first().layoutInput.style.fontFamily)
  }

  @Test
  fun noStyleIsSmallerThan12sp() {
    for (s in headings + bodies + labels) assertTrue(s.fontSize.value >= MIN_TEXT_SP)
  }

  @Test
  fun codeIsMonospace() {
    assertEquals(FontFamily.Monospace, CodeTextStyle.fontFamily)
    assertEquals(FontFamily.Monospace, CodeFontFamily)
  }

  @Test
  fun vietnameseTitlesUseHeadingFamily() {
    rule.setContent {
      DevCaptionTheme {
        Text("Cài đặt", style = MaterialTheme.typography.titleLarge)
        Text("Đang nghe", style = MaterialTheme.typography.headlineSmall)
      }
    }
    for (text in listOf("Cài đặt", "Đang nghe")) {
      val out = mutableListOf<TextLayoutResult>()
      rule
        .onNodeWithText(text)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsActions.GetTextLayoutResult)
        ?.action
        ?.invoke(out)
      val style = out.first().layoutInput.style
      assertEquals(HeadingFontFamily, style.fontFamily)
      assertEquals(FontWeight.Bold, style.fontWeight)
    }
  }
}
