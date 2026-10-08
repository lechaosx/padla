package io.github.lechaosx.padla.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_EVENING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import org.robolectric.annotation.Config as Robolectric

/**
 * An interval's row and a span's From and Until rows: each chip with its one picker, the rest of a row with its pickers in
 * turn that change it once at the end, the cross where a value can be removed, and what TalkBack offers in their place.
 */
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
    private var changes = 0

    private fun span(open: Boolean = true) =
        compose.setContent {
            PadlaTheme {
                WhenSection(span.first, span.second, TUESDAY_EVENING, emptyList(), open, if (open) R.string.span_open else R.string.span_switch_back) { from, until ->
                    span = from to until
                    changes++
                }
            }
        }

    /** The row that reads [text] to TalkBack. */
    private fun row(text: String) = compose.onNodeWithContentDescription(text, substring = true)

    private fun showing(title: String) = compose.onNodeWithText(title).assertExists()

    private fun notShowing(title: String) = compose.onNodeWithText(title).assertDoesNotExist()

    private fun ok() {
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
    }

    private fun SemanticsNodeInteraction.actions() = fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun cancel() {
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
    }

    /** Picks [hour] on the time dial. */
    private fun hour(hour: Int) {
        compose.onNodeWithContentDescription("$hour hours").performClick()
        compose.waitForIdle()
    }

    @Test
    fun `tapping an interval's row picks its start and then its end, and changes it once both are picked`() {
        hours()
        row("10:00 to 15:00").performClick()

        showing("From")
        notShowing("Until")
        hour(11)
        ok()
        showing("Until")
        notShowing("From")
        assertEquals(listOf(interval(10, 15)), intervals)
        hour(16)
        ok()
        notShowing("Until")
        assertEquals(listOf(interval(11, 16)), intervals)
    }

    @Test
    fun `cancelling an interval's end leaves the interval as it was`() {
        hours()
        row("10:00 to 15:00").performClick()
        hour(11)
        ok()
        cancel()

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

    private fun addHours() {
        compose.onNodeWithText("Add hours").performClick()
        compose.waitForIdle()
    }

    @Test
    fun `Add hours picks a new interval's start and then its end, and adds it once both are picked`() {
        hours()
        addHours()

        showing("From")
        notShowing("Until")
        hour(17)
        ok()
        showing("Until")
        assertEquals(listOf(interval(10, 15)), intervals)
        hour(21)
        ok()
        notShowing("Until")
        assertEquals(listOf(interval(10, 15), interval(17, 21)), intervals)
    }

    @Test
    fun `Add hours opens its dials at the suggested interval`() {
        hours()
        addHours()
        ok()
        ok()

        assertEquals(listOf(interval(10, 15), interval(16, 20)), intervals)
    }

    @Test
    fun `cancelling either of Add hours' dials adds nothing`() {
        hours()
        addHours()
        cancel()
        notShowing("From")
        assertEquals(listOf(interval(10, 15)), intervals)

        addHours()
        ok()
        cancel()
        notShowing("Until")
        assertEquals(listOf(interval(10, 15)), intervals)
    }

    @Test
    fun `TalkBack reads Add hours as a button that picks the start and end`() {
        hours()

        val node = compose.onNodeWithText("Add hours").fetchSemanticsNode().config
        assertEquals(Role.Button, node[SemanticsProperties.Role])
        assertEquals("Choose start and end", node[SemanticsActions.OnClick].label)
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
    fun `an interval past midnight reads by its times and its length`() {
        intervals = listOf(interval(22, 6))
        hours()

        row("22:00 to 06:00, 8 hours").assertExists()
    }

    /** The dialog titled [title], which is either the date picker or the time dial. */
    private fun dialog(title: String) = compose.onNode(hasText(title) and hasAnyAncestor(isDialog()))

    private val datePicker get() = compose.onNodeWithContentDescription("Switch to text input mode")

    private val timeDial get() = compose.onNodeWithContentDescription("Select hour", substring = true)

    private fun noDialog() = compose.onAllNodes(isDialog()).assertCountEquals(0)

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    /** Picks [date] in the date picker, whose day for the phone's today also says so. */
    private fun day(date: LocalDate) {
        compose.onNodeWithText("${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)} ${date.dayOfMonth} October 2026", substring = true).performClick()
        compose.waitForIdle()
    }

    private val tuesday = TUESDAY_EVENING.toLocalDate()

    @Test
    fun `each chip of a span opens its own picker alone`() {
        span()
        listOf("Wed\u00A07" to "From", "Fri\u00A09" to "Until").forEach { (chip, title) ->
            tap(chip)
            dialog(title).assertExists()
            datePicker.assertExists()
            timeDial.assertDoesNotExist()
            ok()
            noDialog()
        }
        listOf("18:00" to "From", "20:00" to "Until").forEach { (chip, title) ->
            tap(chip)
            dialog(title).assertExists()
            timeDial.assertExists()
            datePicker.assertDoesNotExist()
            ok()
            noDialog()
        }
        assertEquals(wednesday to wednesday.plusDays(2).withHour(20), span)
    }

    @Test
    fun `a date keeps its end's time, and moving the start keeps the length`() {
        span()
        tap("Wed\u00A07")
        day(tuesday.plusDays(2))
        ok()
        assertEquals(wednesday.plusDays(1) to wednesday.plusDays(3).withHour(20), span)

        tap("Sat\u00A010")
        day(tuesday.plusDays(6))
        ok()
        assertEquals(wednesday.plusDays(1) to wednesday.plusDays(5).withHour(20), span)
    }

    /** The row of a span that TalkBack reads as [text], tapped on its label rather than a chip. */
    private fun tapRow(text: String) {
        compose.onNodeWithContentDescription(text).performTouchInput { click(Offset(24.dp.toPx(), centerY)) }
        compose.waitForIdle()
    }

    /** The one chip of the row of a span that TalkBack reads as [text], which TalkBack reads as part of the row. */
    private fun tapChip(text: String) {
        compose.onNodeWithContentDescription(text).performTouchInput { click(Offset(90.dp.toPx(), centerY)) }
        compose.waitForIdle()
    }

    @Test
    fun `tapping a span's row picks its date and then its time, and changes it once both are picked`() {
        span()
        tapRow("From, Wed\u00A07, 18:00")
        dialog("From").assertExists()
        datePicker.assertExists()
        day(tuesday.plusDays(2))
        ok()

        timeDial.assertExists()
        assertEquals(0, changes)
        hour(9)
        ok()
        noDialog()
        val thursday = tuesday.plusDays(2).atTime(9, 0)
        assertEquals(thursday to thursday.plus(Duration.between(wednesday, wednesday.plusDays(2).withHour(20))), span)
        assertEquals(1, changes)

        tapRow("Until, Sat\u00A010, 11:00")
        dialog("Until").assertExists()
        day(tuesday.plusDays(6))
        ok()
        hour(15)
        ok()
        assertEquals(thursday to tuesday.plusDays(6).atTime(15, 0), span)
        assertEquals(2, changes)
    }

    @Test
    fun `cancelling a span's time after its date leaves the span as it was`() {
        val before = span
        span()
        listOf("From, Wed\u00A07, 18:00", "Until, Fri\u00A09, 20:00").forEach { row ->
            tapRow(row)
            day(tuesday.plusDays(5))
            ok()
            timeDial.assertExists()
            cancel()
            noDialog()
        }
        assertEquals(before, span)
        assertEquals(0, changes)
    }

    @Test
    fun `the cross on From starts the span now and keeps its length`() {
        val until = wednesday.plusDays(2).withHour(20)
        span()
        compose.onNodeWithContentDescription("Start now").performClick()
        compose.waitForIdle()
        noDialog()
        assertEquals(null to until.minus(Duration.between(TUESDAY_EVENING, wednesday)), span)
        compose.onNodeWithContentDescription("Start now").assertDoesNotExist()
    }

    @Test
    fun `Now is one chip that picks a date and then a time, from the start of the day`() {
        val until = wednesday.plusDays(2).withHour(20)
        span = null to until
        span()
        tapChip("From, Now")
        datePicker.assertExists()
        day(tuesday.plusDays(2))
        ok()
        timeDial.assertExists()
        ok()
        val thursday = tuesday.plusDays(2).atStartOfDay()
        assertEquals(thursday to thursday.plus(Duration.between(TUESDAY_EVENING, until)), span)
    }

    @Test
    fun `a tap on the row of Now picks the start as the chip does`() {
        span = null to wednesday
        span()
        tapRow("From, Now")
        datePicker.assertExists()
        ok()
        timeDial.assertExists()
        cancel()
        assertEquals(null to wednesday, span)
    }

    @Test
    fun `picking today from Now keeps the span as it is`() {
        val midnight = tuesday.plusDays(1).atStartOfDay()
        span = null to midnight
        span()
        tapChip("From, Now")
        ok()
        ok()
        assertEquals(null to midnight, span)
    }

    @Test
    fun `a start moved into the past starts now, and the end moves by as much as the start shown did`() {
        val eight = TUESDAY_EVENING.withHour(20).withMinute(0)
        span = eight to eight.plusHours(2)
        span()
        tap("20:00")
        hour(19)
        ok()
        assertEquals(null to eight.plusHours(2).minus(Duration.between(TUESDAY_EVENING, eight)), span)
    }

    @Test
    fun `the cross on a caller rule's Until clears its end, and No end picks a date and then a time, from the end of the day`() {
        span()
        compose.onNodeWithContentDescription("Remove end").performClick()
        compose.waitForIdle()
        noDialog()
        assertEquals(wednesday to null, span)
        compose.onNodeWithContentDescription("Remove end").assertDoesNotExist()

        tapChip("Until, No end")
        datePicker.assertExists()
        day(tuesday.plusDays(3))
        ok()
        assertEquals(wednesday to null, span)
        ok()
        assertEquals(wednesday to tuesday.plusDays(4).atStartOfDay(), span)
        compose.onNodeWithText("Fri\u00A09").assertExists()
        compose.onNodeWithText("24:00").assertExists()
    }

    @Test
    fun `an exception's end has no cross, and one without an end reads as switching back`() {
        span = wednesday to null
        span(open = false)

        compose.onNodeWithContentDescription("Remove end").assertDoesNotExist()
        tapChip("Until, When you switch back")
        datePicker.assertExists()
        day(tuesday.plusDays(3))
        ok()
        timeDial.assertExists()
        ok()
        assertEquals(wednesday to tuesday.plusDays(4).atStartOfDay(), span)
        compose.onNodeWithContentDescription("Remove end").assertDoesNotExist()
    }

    @Test
    fun `a start at midnight reads as the start of its day, and an end at midnight as the end of the day it closes`() {
        val thursday = tuesday.plusDays(2).atStartOfDay()
        span = thursday to thursday.plusDays(2)
        span()

        listOf("Thu\u00A08", "00:00", "Fri\u00A09", "24:00").forEach { compose.onNodeWithText(it).assertExists() }
        tap("24:00")
        ok()
        assertEquals(thursday to thursday.plusDays(2), span)
    }

    @Test
    fun `the end's dial at midnight ends the day the end is on`() {
        span()
        tap("20:00")
        compose.onNodeWithContentDescription("0 hours").performClick()
        ok()
        assertEquals(wednesday to tuesday.plusDays(4).atStartOfDay(), span)
    }

    @Test
    fun `TalkBack reads each row of a span and each chip with its row, and says what a tap changes`() {
        span = null to wednesday
        span()

        fun label(text: String) = compose.onNodeWithContentDescription(text).fetchSemanticsNode().config[SemanticsActions.OnClick].label
        assertEquals("Change date and time", label("From, Now"))
        assertEquals("Change date and time", label("Until, Wed\u00A07, 18:00"))
        assertEquals("Change date", label("Until, Wed\u00A07"))
        assertEquals("Change time", label("Until, 18:00"))
    }

    @Test
    fun `a span that ends before it starts marks its end as an error`() {
        span = wednesday to wednesday.minusHours(1)
        span()

        compose.onNodeWithText("17:00").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        compose.onNodeWithText("18:00").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
    }
}
