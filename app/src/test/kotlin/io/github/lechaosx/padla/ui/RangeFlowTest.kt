package io.github.lechaosx.padla.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assert
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_EVENING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.LocalTime
import org.robolectric.annotation.Config as Robolectric

/** A range row's three targets, the start, the end, and the rest of the row, and what TalkBack offers in their place. */
@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open. British English has a 24-hour clock.
@Robolectric(sdk = [35], qualifiers = "en-rGB-w411dp-h914dp-xxhdpi")
@OptIn(ExperimentalTestApi::class)
class RangeFlowTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private fun interval(start: Int, end: Int) = Interval(LocalTime.of(start, 0), LocalTime.of(end, 0))

    private var intervals by mutableStateOf(listOf(interval(10, 15)))

    private fun hours(overlapping: Set<Int> = emptySet()) =
        compose.setContent { PadlaTheme { HoursList(intervals, overlapping, { intervals = it(intervals) }) } }

    private val wednesday = TUESDAY_EVENING.plusDays(1).withHour(18).withMinute(0)
    private var span by mutableStateOf<Pair<LocalDateTime?, LocalDateTime?>>(wednesday to wednesday.plusDays(2).withHour(20))

    private fun span(open: Boolean = true) =
        compose.setContent { PadlaTheme { WhenSection(span.first, span.second, TUESDAY_EVENING, emptyList(), open) { from, until -> span = from to until } } }

    /** The row that reads [text] to TalkBack. */
    private fun row(text: String) = compose.onNodeWithContentDescription(text, substring = true)

    private fun showing(title: String) = compose.onNodeWithText(title).assertExists()

    private fun notShowing(title: String) = compose.onNodeWithText(title).assertDoesNotExist()

    private fun ok() {
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
    }

    private fun SemanticsNodeInteraction.actions() = fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    @Test
    fun `tapping an interval's row picks its start and then its end`() {
        hours()
        row("10:00 to 15:00").performClick()

        showing("From")
        notShowing("Until")
        ok()
        showing("Until")
        notShowing("From")
        ok()
        notShowing("Until")
        assertEquals(listOf(interval(10, 15)), intervals)
    }

    @Test
    fun `tapping an interval's start picks only its start`() {
        hours()
        row("10:00 to 15:00").performTouchInput { click(Offset(24.dp.toPx(), centerY)) }

        showing("From")
        ok()
        notShowing("Until")
    }

    @Test
    fun `TalkBack edits an interval's start or end alone, and removes it`() {
        intervals = listOf(interval(10, 12), interval(13, 15))
        hours()

        row("10:00 to 12:00").performCustomAccessibilityActionWithLabel("Edit end")
        showing("Until")
        notShowing("From")
        ok()
        notShowing("Until")

        row("10:00 to 12:00").performCustomAccessibilityActionWithLabel("Edit start")
        showing("From")
        ok()
        notShowing("Until")

        assertEquals("Edit start and end", row("10:00 to 12:00").fetchSemanticsNode().config[SemanticsActions.OnClick].label)

        row("13:00 to 15:00").performCustomAccessibilityActionWithLabel("Remove")
        compose.waitForIdle()
        assertEquals(listOf(interval(10, 12)), intervals)
    }

    @Test
    fun `the last interval cannot be removed`() {
        hours()

        assertFalse("Remove" in row("10:00 to 15:00").actions())
    }

    @Test
    fun `overlapping intervals are marked as errors`() {
        intervals = listOf(interval(8, 12), interval(11, 13), interval(14, 15))
        hours(overlapping = setOf(0, 1))

        row("08:00 to 12:00").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        row("11:00 to 13:00").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        row("14:00 to 15:00").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
    }

    @Test
    fun `tapping a span's row picks the day and time of its start, and then the time of its end on that day or the next`() {
        span()
        row("Wed 18:00 to").performClick()

        showing("From")
        ok()
        showing("From")
        ok()
        showing("Until")
        ok()
        notShowing("Until")
        assertEquals(wednesday to wednesday.withHour(20), span)
    }

    @Test
    fun `a rule that applies always gets a span of times from a tap on its row, and stays one while it is picked`() {
        span = null to null
        span()
        row("Now to").performClick()

        showing("From")
        ok()
        showing("From")
        ok()
        showing("Until")
        ok()
        notShowing("Until")
        val start = TUESDAY_EVENING.plusHours(1)
        assertEquals(start to start.plusHours(1), span)
    }

    @Test
    fun `a span's end alone is picked by its day and time`() {
        span()
        row("Wed 18:00 to").performCustomAccessibilityActionWithLabel("Edit end")

        showing("Until")
        notShowing("From")
        ok()
        showing("Until")
        ok()
        notShowing("Until")
        assertEquals(wednesday to wednesday.plusDays(2).withHour(20), span)
    }

    @Test
    fun `tapping a span of whole days picks both days at once`() {
        val monday = LocalDateTime.of(2026, 10, 12, 0, 0)
        span = monday to monday.plusDays(5)
        span()
        row("Mon\u00A012 to Fri\u00A016").performClick()

        ok()
        compose.onNodeWithText("OK").assertDoesNotExist()
        assertEquals(monday to monday.plusDays(5), span)
    }

    @Test
    fun `removing clears a caller rule's end while it has one, and then its start, which makes it apply always`() {
        span()
        row("Wed 18:00 to").performCustomAccessibilityActionWithLabel("Remove")
        compose.waitForIdle()
        assertEquals(wednesday to null, span)

        row("Wed 18:00 to").performCustomAccessibilityActionWithLabel("Remove")
        compose.waitForIdle()
        assertEquals(null to null, span)
        assertFalse("Remove" in row("Now to").actions())
    }

    @Test
    fun `an exception's span cannot be removed`() {
        span(open = false)

        assertFalse("Remove" in row("Wed 18:00 to").actions())
    }

    @Test
    fun `a span that ends before it starts is marked as an error`() {
        span = wednesday to wednesday.minusHours(1)
        span()

        row("Wed 18:00 to").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
    }
}
