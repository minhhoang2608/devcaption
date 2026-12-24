package io.github.minhhoang2608.devcaption.ui.a11y

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import io.github.minhhoang2608.devcaption.ui.theme.DevCaptionTheme
import org.junit.Assert.assertTrue

/** Smallest touch target. The density is 1 in these tests, so dp and px are the same. */
private const val MIN_TARGET = 48f

/** Shows [content] in the app theme at density 1 and [fontScale]. */
internal fun ComposeContentTestRule.showAt(fontScale: Float, content: @Composable () -> Unit) =
  setContent {
    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
      DevCaptionTheme { content() }
    }
  }

/** More controls than any audited screen has: a sweep that gets here does not end. */
private const val MAX_CONTROLS = 500

/**
 * Runs [checkControl] on every clickable node, including list rows that only appear after a scroll.
 * Returns the test tags of the checked nodes.
 */
internal fun ComposeTestRule.auditControls(): Set<String> {
  val seen = mutableSetOf<String>()
  val tags = mutableSetOf<String>()
  while (true) {
    val next = controls().firstOrNull { seen.add("${it.id} ${it.describe()}") } ?: return tags
    check(seen.size <= MAX_CONTROLS) { "The sweep does not end: ${next.describe()}" }
    next.config.getOrNull(SemanticsProperties.TestTag)?.let { tags += it }
    checkControl(SemanticsMatcher("id = ${next.id}") { it.id == next.id }, next.describe())
  }
}

/**
 * The control can be scrolled into view completely, takes touches on at least 48 x 48 dp that no
 * other control covers, has a label for TalkBack, and shows its whole text.
 */
internal fun ComposeTestRule.checkControl(matcher: SemanticsMatcher, name: String) {
  val control = onNode(matcher)
  if (hasAnyAncestor(hasScrollAction()).matches(control.fetchSemanticsNode())) {
    control.performScrollTo()
    scrollClearOfBars(control)
  }
  control.assertIsDisplayed()
  val node = control.fetchSemanticsNode()

  // boundsInRoot is clipped by the parents, size is not.
  val visible = node.boundsInRoot
  assertTrue(
    "$name is cut off: $visible of ${node.size}",
    visible.width >= node.size.width - 1 && visible.height >= node.size.height - 1,
  )

  val touch = node.touchBoundsInRoot
  assertTrue(
    "$name touch target is $touch",
    touch.width >= MIN_TARGET - 0.5f && touch.height >= MIN_TARGET - 0.5f,
  )
  // Compose extends a small target to 48dp, which only helps while nothing else is there.
  controls()
    .filter { it.id != node.id && it.top().id == node.top().id }
    .filter { !it.isIn(node) && !node.isIn(it) }
    // The dark area behind a bottom sheet fills the window and lies below everything else.
    .filter { it.size != it.top().size }
    .forEach {
      assertTrue(
        "$name touch target is covered by ${it.describe()}",
        !it.boundsInRoot.overlaps(touch.deflate(1f)),
      )
    }

  if (SemanticsActions.SetText !in node.config) {
    assertTrue("$name has no label", node.labels().any { l -> l.any { it.isLetterOrDigit() } })
  }
  checkTextIsWhole(node.id, name)
}

/**
 * A tab list runs behind the floating bars, and [performScrollTo] stops at the edge of the window.
 * Scrolls on until the node is above the bars, as a thumb would.
 */
internal fun ComposeTestRule.scrollClearOfBars(target: SemanticsNodeInteraction) {
  val bars = onAllNodesWithTag("bottom_bars").fetchSemanticsNodes().firstOrNull() ?: return
  val node = target.fetchSemanticsNode()
  val overlap = node.boundsInRoot.bottom - bars.boundsInRoot.top
  if (overlap <= 0f) return
  val scrollable =
    generateSequence(node) { it.parent }.firstOrNull { SemanticsActions.ScrollBy in it.config }
  scrollable ?: return
  onNode(SemanticsMatcher("id = ${scrollable.id}") { it.id == scrollable.id })
    .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, overlap) }
}

private fun ComposeTestRule.checkTextIsWhole(id: Int, name: String) {
  val inControl = SemanticsMatcher("in node $id") { n -> n.withParents().any { it.id == id } }
  onAllNodes(inControl, useUnmergedTree = true)
    .fetchSemanticsNodes()
    // A text field scrolls its own text.
    .filter { n -> n.withParents().none { SemanticsActions.SetText in it.config } }
    .forEach { n ->
      val out = mutableListOf<TextLayoutResult>()
      n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
      val text = out.firstOrNull() ?: return@forEach
      val paragraph = text.multiParagraph
      val where = "$name: \"${text.layoutInput.text}\""
      assertTrue("$where loses lines", !paragraph.didExceedMaxLines)
      assertTrue("$where is too tall for ${n.size}", paragraph.height <= n.size.height + 1f)
      assertTrue(
        "$where has a word wider than ${n.size}",
        paragraph.minIntrinsicWidth <= n.size.width + 1f,
      )
    }
}

private fun ComposeTestRule.controls(): List<SemanticsNode> =
  onAllNodes(hasClickAction()).fetchSemanticsNodes()

private fun SemanticsNode.withParents() = generateSequence(this) { it.parent }

private fun SemanticsNode.isIn(other: SemanticsNode) = withParents().any { it.id == other.id }

/** The window's root node. A dialog, menu or sheet is its own window. */
private fun SemanticsNode.top() = withParents().last()

private fun SemanticsNode.labels(): List<String> =
  config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
    config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

private fun SemanticsNode.describe(): String =
  (listOfNotNull(config.getOrNull(SemanticsProperties.TestTag)) + labels()).joinToString(" | ")
