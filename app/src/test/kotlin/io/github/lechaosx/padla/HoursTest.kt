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

fun weekly(vararg days: DayOfWeek, intervals: List<Interval>) = Weekly(days.toSet(), intervals)

/** An exception that makes the user available from [from] until [until], or until switched back if null. */
fun available(from: LocalDateTime, until: LocalDateTime?, id: Long = 0) = HourRule(Once(from, until, available = true), id)

/** An exception that makes the user unavailable from [from] until [until], or until switched back if null. */
fun unavailable(from: LocalDateTime, until: LocalDateTime?, id: Long = 0) = HourRule(Once(from, until, available = false), id)

/** A configuration with working days on weekdays nine to five. */
fun nineToFive(enabled: Boolean = false) = Config(enabled = enabled, hours = listOf(HourRule(NINE_TO_FIVE, id = 1)))

/** Working hours made of working days during each of [weeks]. */
fun hours(vararg weeks: Weekly) = weeks.map { HourRule(it) }

private val weekdays = arrayOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY)

class HoursTest {
    @Test
    fun `the default working hours are weekdays ten to three`() {
        val hours = Config().hours

        assertTrue(hours.availableAt(at(MONDAY, "10:00")))
        assertTrue(hours.availableAt(at(FRIDAY, "14:59")))
        assertFalse(hours.availableAt(at(WEDNESDAY, "09:59")))
        assertFalse(hours.availableAt(at(WEDNESDAY, "15:00")))
        assertFalse(hours.availableAt(at(SATURDAY, "12:00")))
        assertFalse(hours.availableAt(at(SUNDAY, "12:00")))
    }

    @Test
    fun `an interval ending before it starts crosses midnight`() {
        val night = weekly(FRIDAY, intervals = listOf(interval("22:00", "06:00")))

        assertFalse(night.covers(at(FRIDAY, "21:59")))
        assertTrue(night.covers(at(FRIDAY, "23:30")))
        assertTrue(night.covers(at(SATURDAY, "05:59")))
        assertFalse(night.covers(at(SATURDAY, "06:00")))
    }

    @Test
    fun `an interval ending when it starts lasts 24 hours`() {
        val day = weekly(MONDAY, intervals = listOf(interval("08:00", "08:00")))

        assertFalse(day.covers(at(MONDAY, "07:59")))
        assertTrue(day.covers(at(MONDAY, "08:00")))
        assertTrue(day.covers(at(TUESDAY, "07:59")))
        assertFalse(day.covers(at(TUESDAY, "08:00")))
    }

    @Test
    fun `a Sunday night interval continues into Monday`() {
        val night = weekly(SUNDAY, intervals = listOf(interval("22:00", "02:00")))

        assertTrue(night.covers(at(MONDAY, "01:00")))
        assertTrue(night.covers(at(MONDAY, "01:00", week = 1)))
        assertFalse(night.covers(at(MONDAY, "02:00", week = 1)))
    }

    @Test
    fun `one weekly rule holds a day with a pause between its intervals`() {
        val lunch = weekly(*weekdays, intervals = listOf(interval("08:00", "12:00"), interval("13:00", "17:00")))

        assertTrue(lunch.covers(at(TUESDAY, "11:59")))
        assertFalse(lunch.covers(at(TUESDAY, "12:00")))
        assertFalse(lunch.covers(at(TUESDAY, "12:59")))
        assertTrue(lunch.covers(at(TUESDAY, "13:00")))
        assertFalse(lunch.covers(at(TUESDAY, "17:00")))
        assertEquals(at(TUESDAY, "12:00"), hours(lunch).nextChangeAfter(at(TUESDAY, "10:00")))
        assertEquals(at(TUESDAY, "13:00"), hours(lunch).nextChangeAfter(at(TUESDAY, "12:00")))
        assertEquals(at(WEDNESDAY, "08:00"), hours(lunch).nextChangeAfter(at(TUESDAY, "17:00")))
    }

    @Test
    fun `a Once rule covers its start but not its end`() {
        val call = Once(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "19:00"), available = true)

        assertFalse(call.covers(at(WEDNESDAY, "17:59")))
        assertTrue(call.covers(at(WEDNESDAY, "18:00")))
        assertFalse(call.covers(at(WEDNESDAY, "19:00")))
    }

    @Test
    fun `the first rule that covers a moment decides, across working days and exceptions`() {
        val call = HourRule(weekly(FRIDAY, intervals = listOf(interval("09:00", "10:00"))))
        val vacation = unavailable(at(MONDAY, "00:00"), at(SATURDAY, "00:00"))
        val evening = available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00"))
        val week = HourRule(weekly(*weekdays, intervals = listOf(interval("09:00", "17:00"))))
        val rules = listOf(call, evening, vacation, week)

        assertEquals(vacation, rules.decidingAt(at(WEDNESDAY, "10:00")))
        assertEquals(evening, rules.decidingAt(at(WEDNESDAY, "19:00")))
        assertEquals(week, rules.decidingAt(at(FRIDAY, "10:00", week = 1)))
        assertNull(rules.decidingAt(at(FRIDAY, "18:00", week = 1)))
        assertFalse(rules.availableAt(at(WEDNESDAY, "10:00")))
        assertTrue(rules.availableAt(at(WEDNESDAY, "19:00")))
        assertFalse(rules.availableAt(at(FRIDAY, "18:00", week = 1)))
        // Working days above an exception still decide during it: every Friday from nine to ten, even on vacation.
        assertEquals(call, rules.decidingAt(at(FRIDAY, "09:30")))
        assertTrue(rules.availableAt(at(FRIDAY, "09:30")))
        assertFalse(rules.availableAt(at(FRIDAY, "10:30")))
    }

    @Test
    fun `working days are always working time, so their order among themselves does not matter`() {
        val week = weekly(*weekdays, intervals = listOf(interval("09:00", "17:00")))
        val saturday = weekly(SATURDAY, intervals = listOf(interval("10:00", "12:00")))

        for (time in listOf(at(FRIDAY, "10:00"), at(SATURDAY, "11:00"), at(SATURDAY, "13:00"), at(SUNDAY, "11:00"))) {
            assertEquals("$time", hours(week, saturday).availableAt(time), hours(saturday, week).availableAt(time))
        }
    }

    @Test
    fun `weekly rules sharing a day add their intervals`() {
        val rules = hours(
            weekly(*weekdays, intervals = listOf(interval("09:00", "12:00"))),
            weekly(WEDNESDAY, SATURDAY, intervals = listOf(interval("14:00", "16:00"))),
        )

        assertTrue(rules.availableAt(at(WEDNESDAY, "10:00")))
        assertTrue(rules.availableAt(at(WEDNESDAY, "15:00")))
        assertFalse(rules.availableAt(at(TUESDAY, "15:00")))
        assertTrue(rules.availableAt(at(SATURDAY, "15:00")))
        assertEquals(at(WEDNESDAY, "14:00"), rules.nextChangeAfter(at(WEDNESDAY, "12:00")))
    }

    @Test
    fun `overlapping and touching intervals make one change`() {
        val overlapping = hours(
            weekly(MONDAY, intervals = listOf(interval("09:00", "13:00"), interval("11:00", "15:00"))),
            weekly(MONDAY, intervals = listOf(interval("14:00", "17:00"))),
        )
        val touching = hours(weekly(MONDAY, intervals = listOf(interval("09:00", "12:00"))), weekly(MONDAY, intervals = listOf(interval("12:00", "17:00"))))

        assertEquals(at(MONDAY, "17:00"), overlapping.nextChangeAfter(at(MONDAY, "10:00")))
        assertTrue(touching.availableAt(at(MONDAY, "12:00")))
        assertEquals(at(MONDAY, "17:00"), touching.nextChangeAfter(at(MONDAY, "10:00")))
    }

    @Test
    fun `an overnight interval merges with the next day's interval across the week's end`() {
        val rules = hours(weekly(SUNDAY, intervals = listOf(interval("22:00", "02:00"))), weekly(MONDAY, intervals = listOf(interval("01:00", "03:00"))))

        assertTrue(rules.availableAt(at(MONDAY, "02:30", week = 1)))
        assertEquals(at(MONDAY, "03:00", week = 1), rules.nextChangeAfter(at(SUNDAY, "23:00")))
        assertEquals(at(SUNDAY, "22:00"), rules.nextChangeAfter(at(MONDAY, "03:00")))
    }

    @Test
    fun `the next change wraps from Friday to Monday and follows an overnight interval into the next day`() {
        val night = hours(weekly(FRIDAY, intervals = listOf(interval("22:00", "06:00"))))

        assertEquals(at(WEDNESDAY, "17:00"), nineToFive().hours.nextChangeAfter(at(WEDNESDAY, "09:00")))
        assertEquals(at(MONDAY, "09:00", week = 1), nineToFive().hours.nextChangeAfter(at(FRIDAY, "18:00")))
        assertEquals(at(SATURDAY, "06:00"), night.nextChangeAfter(at(FRIDAY, "23:00")))
        assertEquals(at(FRIDAY, "22:00", week = 1), night.nextChangeAfter(at(SATURDAY, "06:00")))
    }

    @Test
    fun `back-to-back days make one change`() {
        val rules = hours(weekly(MONDAY, intervals = listOf(interval("09:00", "09:00"))), weekly(TUESDAY, intervals = listOf(interval("09:00", "17:00"))))

        assertEquals(at(TUESDAY, "17:00"), rules.nextChangeAfter(at(MONDAY, "12:00")))
    }

    @Test
    fun `weekly rules without days or intervals never apply`() {
        listOf(emptyList(), hours(weekly(intervals = listOf(interval("09:00", "17:00")))), hours(weekly(*weekdays, intervals = emptyList()))).forEach { rules ->
            assertFalse(rules.availableAt(at(WEDNESDAY, "12:00")))
            assertNull(rules.nextChangeAfter(at(MONDAY, "12:00")))
        }
    }

    @Test
    fun `rules that always say the same never change, also when their edges do not change it`() {
        val always = hours(weekly(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00"))))
        val redundant = listOf(unavailable(at(SATURDAY, "10:00"), at(SATURDAY, "12:00")))

        assertTrue(always.availableAt(at(THURSDAY, "12:00")))
        assertNull(always.nextChangeAfter(at(MONDAY, "12:00")))
        assertNull(redundant.nextChangeAfter(at(MONDAY, "12:00")))
    }

    @Test
    fun `an exception without an end covers everything from its start`() {
        val open = Once(at(WEDNESDAY, "18:00"), null, available = true)

        assertFalse(open.covers(at(WEDNESDAY, "17:59")))
        assertTrue(open.covers(at(WEDNESDAY, "18:00")))
        assertTrue(open.covers(at(WEDNESDAY, "18:00", week = 50)))
    }

    @Test
    fun `a change at the start of an exception without an end far ahead is found`() {
        val later = listOf(available(at(MONDAY, "10:00", week = 5), null))

        assertEquals(at(MONDAY, "10:00", week = 5), later.nextChangeAfter(at(MONDAY, "12:00")))
        assertNull(later.nextChangeAfter(at(MONDAY, "10:00", week = 5)))
    }

    @Test
    fun `a change after a Once rule far ahead is found`() {
        val later = listOf(available(at(MONDAY, "10:00", week = 5), at(MONDAY, "11:00", week = 5)))

        assertEquals(at(MONDAY, "10:00", week = 5), later.nextChangeAfter(at(MONDAY, "12:00")))
    }

    @Test
    fun `ranges of working days that share a moment overlap, also past midnight, and touching ones do not`() {
        fun overlapping(vararg intervals: Interval) = weekly(MONDAY, intervals = intervals.toList()).overlapping()

        assertEquals(emptySet<Int>(), overlapping(interval("08:00", "12:00"), interval("12:00", "16:00")))
        assertEquals(setOf(0, 1), overlapping(interval("08:00", "12:00"), interval("11:00", "16:00")))
        assertEquals(setOf(1, 2), overlapping(interval("06:00", "07:00"), interval("22:00", "02:00"), interval("01:00", "03:00")))
        assertEquals(setOf(0, 1), overlapping(interval("09:00", "17:00"), interval("09:00", "17:00")))
        assertEquals(emptySet<Int>(), overlapping(interval("22:00", "06:00"), interval("08:00", "12:00")))
        assertEquals(setOf(0, 1), overlapping(interval("08:00", "08:00"), interval("10:00", "11:00")))
    }
}
