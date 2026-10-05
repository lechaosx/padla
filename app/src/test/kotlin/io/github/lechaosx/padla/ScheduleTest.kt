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

fun shift(start: String, end: String) = Shift(LocalTime.parse(start), LocalTime.parse(end))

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
    fun `a shift ending before it starts crosses midnight`() {
        val hours = Schedule(mapOf(FRIDAY to shift("22:00", "06:00")))

        assertFalse(hours.isWorkingAt(at(FRIDAY, "21:59")))
        assertTrue(hours.isWorkingAt(at(FRIDAY, "23:30")))
        assertTrue(hours.isWorkingAt(at(SATURDAY, "05:59")))
        assertFalse(hours.isWorkingAt(at(SATURDAY, "06:00")))
    }

    @Test
    fun `a shift ending when it starts lasts 24 hours`() {
        val hours = Schedule(mapOf(MONDAY to shift("08:00", "08:00")))

        assertFalse(hours.isWorkingAt(at(MONDAY, "07:59")))
        assertTrue(hours.isWorkingAt(at(MONDAY, "08:00")))
        assertTrue(hours.isWorkingAt(at(TUESDAY, "07:59")))
        assertFalse(hours.isWorkingAt(at(TUESDAY, "08:00")))
    }

    @Test
    fun `a Sunday night shift continues into Monday`() {
        val hours = Schedule(mapOf(SUNDAY to shift("22:00", "02:00")))

        assertTrue(hours.isWorkingAt(at(MONDAY, "01:00", week = 1)))
        assertFalse(hours.isWorkingAt(at(MONDAY, "02:00", week = 1)))
    }

    @Test
    fun `next transition during a shift is its end`() {
        assertEquals(at(WEDNESDAY, "17:00"), Schedule.DEFAULT.nextTransitionAfter(at(WEDNESDAY, "10:00")))
    }

    @Test
    fun `next transition at a shift start is that shift's end`() {
        assertEquals(at(WEDNESDAY, "17:00"), Schedule.DEFAULT.nextTransitionAfter(at(WEDNESDAY, "09:00")))
    }

    @Test
    fun `next transition after Friday work wraps to Monday`() {
        assertEquals(at(MONDAY, "09:00", week = 1), Schedule.DEFAULT.nextTransitionAfter(at(FRIDAY, "18:00")))
    }

    @Test
    fun `next transition of an overnight shift is on the next day`() {
        val hours = Schedule(mapOf(FRIDAY to shift("22:00", "06:00")))

        assertEquals(at(SATURDAY, "06:00"), hours.nextTransitionAfter(at(FRIDAY, "23:00")))
        assertEquals(at(FRIDAY, "22:00", week = 1), hours.nextTransitionAfter(at(SATURDAY, "06:00")))
    }

    @Test
    fun `back-to-back shifts make one transition`() {
        val hours = Schedule(mapOf(MONDAY to shift("09:00", "09:00"), TUESDAY to shift("09:00", "17:00")))

        assertEquals(at(TUESDAY, "17:00"), hours.nextTransitionAfter(at(MONDAY, "12:00")))
    }

    @Test
    fun `a schedule that never changes has no transition`() {
        val always = Schedule(DayOfWeek.entries.associateWith { shift("00:00", "00:00") })

        assertNull(Schedule(emptyMap()).nextTransitionAfter(at(MONDAY, "12:00")))
        assertTrue(always.isWorkingAt(at(THURSDAY, "12:00")))
        assertNull(always.nextTransitionAfter(at(MONDAY, "12:00")))
    }
}
