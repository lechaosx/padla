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
 * An interval's row with its three targets, the start, the end, and the rest of the row, and what TalkBack offers in their
 * place, and a span's chips, each with its one picker.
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

    private fun span(open: Boolean = true) =
        compose.setContent {
            PadlaTheme {
                WhenSection(span.first, span.second, TUESDAY_EVENING, emptyList(), open, if (open) R.string.span_open else R.string.span_switch_back) { from, until -> span = from to until }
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

    @Test
    fun `Now starts the span now as one chip, which picks the start of a day`() {
        val until = wednesday.plusDays(2).withHour(20)
        span()
        tap("18:00")
        tap("Now")
        noDialog()
        val keptUntil = until.minus(Duration.between(TUESDAY_EVENING, wednesday))
        assertEquals(null to keptUntil, span)

        tap("Now")
        datePicker.assertExists()
        day(tuesday.plusDays(2))
        ok()
        val thursday = tuesday.plusDays(2).atStartOfDay()
        assertEquals(thursday to thursday.plus(Duration.between(TUESDAY_EVENING, keptUntil)), span)
    }

    @Test
    fun `picking today from Now keeps the span as it is`() {
        val midnight = tuesday.plusDays(1).atStartOfDay()
        span = null to midnight
        span()
        tap("Now")
        ok()
        assertEquals(null to midnight, span)
    }

    @Test
    fun `a start moved into the past starts now, and the end moves by as much as the start shown did`() {
        val eight = TUESDAY_EVENING.withHour(20).withMinute(0)
        span = eight to eight.plusHours(2)
        span()
        tap("20:00")
        compose.onNodeWithContentDescription("19 hours").performClick()
        ok()
        assertEquals(null to eight.plusHours(2).minus(Duration.between(TUESDAY_EVENING, eight)), span)
    }

    @Test
    fun `No end on a caller rule clears the end as one chip, which picks the end of a day`() {
        span()
        tap("20:00")
        tap("No end")
        noDialog()
        assertEquals(wednesday to null, span)

        tap("No end")
        datePicker.assertExists()
        day(tuesday.plusDays(3))
        ok()
        assertEquals(wednesday to tuesday.plusDays(4).atStartOfDay(), span)
        compose.onNodeWithText("Fri\u00A09").assertExists()
        compose.onNodeWithText("24:00").assertExists()
    }

    @Test
    fun `an exception's end is never cleared, and one without an end reads as switching back`() {
        span = wednesday to null
        span(open = false)

        tap("When you switch back")
        datePicker.assertExists()
        compose.onNodeWithText("No end").assertDoesNotExist()
        day(tuesday.plusDays(3))
        ok()
        assertEquals(wednesday to tuesday.plusDays(4).atStartOfDay(), span)

        tap("24:00")
        timeDial.assertExists()
        compose.onNodeWithText("No end").assertDoesNotExist()
        ok()

        tap("18:00")
        tap("Now")
        assertEquals(null to tuesday.plusDays(4).atStartOfDay().minus(Duration.between(TUESDAY_EVENING, wednesday)), span)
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
    fun `TalkBack reads each chip of a span with its row, and says what a tap changes`() {
        span = null to wednesday
        span()

        fun label(chip: String) = compose.onNodeWithContentDescription(chip).fetchSemanticsNode().config[SemanticsActions.OnClick].label
        assertEquals("Change date", label("From, Now"))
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
