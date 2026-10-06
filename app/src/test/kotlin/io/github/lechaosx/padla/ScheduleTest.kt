package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** A moment in the week starting Monday 2026-10-05; `week` shifts it by whole weeks. */
fun at(day: DayOfWeek, time: String, week: Long = 0): LocalDateTime =
    LocalDate.of(2026, 10, 5).plusWeeks(week).plusDays(day.ordinal.toLong()).atTime(LocalTime.parse(time))

fun interval(start: String, end: String) = Interval(LocalTime.parse(start), LocalTime.parse(end))

fun block(vararg days: DayOfWeek, intervals: List<Interval>) = Block(days.toSet(), intervals)

fun schedule(vararg blocks: Block) = Schedule(blocks.toList())

private val weekdays = arrayOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY)

class ScheduleTest {
    @Test
    fun `default schedule is weekdays nine to five`() {
        val hours = Schedule.DEFAULT

        assertTrue(hours.isWorkingAt(at(MONDAY, "09:00")))
        assertTrue(hours.isWorkingAt(at(FRIDAY, "16:59")))
        assertFalse(hours.isWorkingAt(at(WEDNESDAY, "08:59")))
        assertFalse(hours.isWorkingAt(at(WEDNESDAY, "17:00")))
        assertFalse(hours.isWorkingAt(at(SATURDAY, "12:00")))
        assertFalse(hours.isWorkingAt(at(SUNDAY, "12:00")))
    }

    @Test
    fun `an interval ending before it starts crosses midnight`() {
        val hours = schedule(block(FRIDAY, intervals = listOf(interval("22:00", "06:00"))))

        assertFalse(hours.isWorkingAt(at(FRIDAY, "21:59")))
        assertTrue(hours.isWorkingAt(at(FRIDAY, "23:30")))
        assertTrue(hours.isWorkingAt(at(SATURDAY, "05:59")))
        assertFalse(hours.isWorkingAt(at(SATURDAY, "06:00")))
    }

    @Test
    fun `an interval ending when it starts lasts 24 hours`() {
        val hours = schedule(block(MONDAY, intervals = listOf(interval("08:00", "08:00"))))

        assertFalse(hours.isWorkingAt(at(MONDAY, "07:59")))
        assertTrue(hours.isWorkingAt(at(MONDAY, "08:00")))
        assertTrue(hours.isWorkingAt(at(TUESDAY, "07:59")))
        assertFalse(hours.isWorkingAt(at(TUESDAY, "08:00")))
    }

    @Test
    fun `a Sunday night interval continues into Monday`() {
        val hours = schedule(block(SUNDAY, intervals = listOf(interval("22:00", "02:00"))))

        assertTrue(hours.isWorkingAt(at(MONDAY, "01:00")))
        assertTrue(hours.isWorkingAt(at(MONDAY, "01:00", week = 1)))
        assertFalse(hours.isWorkingAt(at(MONDAY, "02:00", week = 1)))
    }

    @Test
    fun `a day can have several intervals with a pause between them`() {
        val hours = schedule(block(*weekdays, intervals = listOf(interval("08:00", "12:00"), interval("13:00", "17:00"))))

        assertTrue(hours.isWorkingAt(at(TUESDAY, "11:59")))
        assertFalse(hours.isWorkingAt(at(TUESDAY, "12:00")))
        assertFalse(hours.isWorkingAt(at(TUESDAY, "12:59")))
        assertTrue(hours.isWorkingAt(at(TUESDAY, "13:00")))
        assertFalse(hours.isWorkingAt(at(TUESDAY, "17:00")))
    }

    @Test
    fun `a pause makes transitions`() {
        val hours = schedule(block(*weekdays, intervals = listOf(interval("08:00", "12:00"), interval("13:00", "17:00"))))

        assertEquals(at(TUESDAY, "12:00"), hours.nextTransitionAfter(at(TUESDAY, "10:00")))
        assertEquals(at(TUESDAY, "13:00"), hours.nextTransitionAfter(at(TUESDAY, "12:00")))
        assertEquals(at(TUESDAY, "17:00"), hours.nextTransitionAfter(at(TUESDAY, "13:00")))
        assertEquals(at(WEDNESDAY, "08:00"), hours.nextTransitionAfter(at(TUESDAY, "17:00")))
    }

    @Test
    fun `blocks sharing a day add their intervals`() {
        val hours = schedule(
            block(*weekdays, intervals = listOf(interval("09:00", "12:00"))),
            block(WEDNESDAY, SATURDAY, intervals = listOf(interval("14:00", "16:00"))),
        )

        assertTrue(hours.isWorkingAt(at(WEDNESDAY, "10:00")))
        assertTrue(hours.isWorkingAt(at(WEDNESDAY, "15:00")))
        assertFalse(hours.isWorkingAt(at(TUESDAY, "15:00")))
        assertTrue(hours.isWorkingAt(at(SATURDAY, "15:00")))
        assertEquals(at(WEDNESDAY, "14:00"), hours.nextTransitionAfter(at(WEDNESDAY, "12:00")))
    }

    @Test
    fun `overlapping intervals make one transition`() {
        val hours = schedule(
            block(MONDAY, intervals = listOf(interval("09:00", "13:00"), interval("11:00", "15:00"))),
            block(MONDAY, intervals = listOf(interval("14:00", "17:00"))),
        )

        assertEquals(at(MONDAY, "17:00"), hours.nextTransitionAfter(at(MONDAY, "10:00")))
    }

    @Test
    fun `touching intervals make one transition`() {
        val hours = schedule(
            block(MONDAY, intervals = listOf(interval("09:00", "12:00"))),
            block(MONDAY, intervals = listOf(interval("12:00", "17:00"))),
        )

        assertTrue(hours.isWorkingAt(at(MONDAY, "12:00")))
        assertEquals(at(MONDAY, "17:00"), hours.nextTransitionAfter(at(MONDAY, "10:00")))
    }

    @Test
    fun `an overnight interval merges with the next day's interval across the week's end`() {
        val hours = schedule(
            block(SUNDAY, intervals = listOf(interval("22:00", "02:00"))),
            block(MONDAY, intervals = listOf(interval("01:00", "03:00"))),
        )

        assertTrue(hours.isWorkingAt(at(MONDAY, "02:30", week = 1)))
        assertEquals(at(MONDAY, "03:00", week = 1), hours.nextTransitionAfter(at(SUNDAY, "23:00")))
        assertEquals(at(SUNDAY, "22:00"), hours.nextTransitionAfter(at(MONDAY, "03:00")))
    }

    @Test
    fun `next transition during an interval is its end`() {
        assertEquals(at(WEDNESDAY, "17:00"), Schedule.DEFAULT.nextTransitionAfter(at(WEDNESDAY, "10:00")))
    }

    @Test
    fun `next transition at an interval start is that interval's end`() {
        assertEquals(at(WEDNESDAY, "17:00"), Schedule.DEFAULT.nextTransitionAfter(at(WEDNESDAY, "09:00")))
    }

    @Test
    fun `next transition after Friday work wraps to Monday`() {
        assertEquals(at(MONDAY, "09:00", week = 1), Schedule.DEFAULT.nextTransitionAfter(at(FRIDAY, "18:00")))
    }

    @Test
    fun `next transition of an overnight interval is on the next day`() {
        val hours = schedule(block(FRIDAY, intervals = listOf(interval("22:00", "06:00"))))

        assertEquals(at(SATURDAY, "06:00"), hours.nextTransitionAfter(at(FRIDAY, "23:00")))
        assertEquals(at(FRIDAY, "22:00", week = 1), hours.nextTransitionAfter(at(SATURDAY, "06:00")))
    }

    @Test
    fun `back-to-back days make one transition`() {
        val hours = schedule(
            block(MONDAY, intervals = listOf(interval("09:00", "09:00"))),
            block(TUESDAY, intervals = listOf(interval("09:00", "17:00"))),
        )

        assertEquals(at(TUESDAY, "17:00"), hours.nextTransitionAfter(at(MONDAY, "12:00")))
    }

    @Test
    fun `a schedule without intervals is never working`() {
        listOf(
            schedule(),
            schedule(block(intervals = listOf(interval("09:00", "17:00")))),
            schedule(block(*weekdays, intervals = emptyList())),
        ).forEach { hours ->
            assertFalse(hours.isWorkingAt(at(WEDNESDAY, "12:00")))
            assertNull(hours.nextTransitionAfter(at(MONDAY, "12:00")))
        }
    }

    @Test
    fun `a schedule working all the time has no transition`() {
        val always = schedule(block(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00"))))

        assertTrue(always.isWorkingAt(at(THURSDAY, "12:00")))
        assertNull(always.nextTransitionAfter(at(MONDAY, "12:00")))
    }

    @Test
    fun `a day's worked minutes merge its intervals in order`() {
        val hours = schedule(
            block(MONDAY, intervals = listOf(interval("13:00", "17:00"), interval("09:00", "12:00"))),
            block(MONDAY, intervals = listOf(interval("11:00", "12:30"), interval("17:00", "18:00"))),
        )

        assertEquals(listOf(540 to 750, 780 to 1080), hours.workedMinutes(at(MONDAY, "00:00").toLocalDate()))
        assertEquals(emptyList<Pair<Int, Int>>(), hours.workedMinutes(at(TUESDAY, "00:00").toLocalDate()))
    }

    @Test
    fun `an overnight interval splits between its two days' worked minutes`() {
        val hours = schedule(block(FRIDAY, intervals = listOf(interval("22:00", "06:00"))))

        assertEquals(listOf(1320 to 1440), hours.workedMinutes(at(FRIDAY, "00:00").toLocalDate()))
        assertEquals(listOf(0 to 360), hours.workedMinutes(at(SATURDAY, "00:00").toLocalDate()))
    }

    @Test
    fun `a 24-hour interval covers the rest of its day and the next morning`() {
        val hours = schedule(block(MONDAY, intervals = listOf(interval("08:00", "08:00"))))

        assertEquals(listOf(480 to 1440), hours.workedMinutes(at(MONDAY, "00:00").toLocalDate()))
        assertEquals(listOf(0 to 480), hours.workedMinutes(at(TUESDAY, "00:00").toLocalDate()))
    }
}
