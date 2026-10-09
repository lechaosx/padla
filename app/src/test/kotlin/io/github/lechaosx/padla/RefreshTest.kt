package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDateTime
import java.time.ZoneId

class RefreshTest {
    private val tuesdayEvening = at(TUESDAY, "19:40")
    private val tuesdayMidnight = at(WEDNESDAY, "00:00")

    /** Weekdays nine to five. */
    private val on = nineToFive(enabled = true)

    @Test
    fun `a time shown on the current day needs no refresh before the state changes`() {
        val late = on.copy(hours = hours(weekly(TUESDAY, intervals = listOf(interval("22:00", "23:00")))))
        assertEquals(at(TUESDAY, "22:00"), late.nextRefresh(tuesdayEvening))
    }

    @Test
    fun `a time shown on another day refreshes at midnight, so that it loses its weekday on its day`() {
        assertEquals(tuesdayMidnight, on.nextRefresh(tuesdayEvening))
    }

    @Test
    fun `a state change before midnight comes first`() {
        val night = on.copy(
            hours = listOf(available(at(TUESDAY, "19:00"), at(TUESDAY, "22:00"))) + hours(weekly(TUESDAY, intervals = listOf(interval("22:00", "02:00")))),
        )
        assertEquals(at(TUESDAY, "22:00"), night.nextRefresh(tuesdayEvening))
    }

    @Test
    fun `a state that never changes needs no refresh`() {
        assertNull(on.copy(hours = emptyList()).nextRefresh(tuesdayEvening))
        assertNull(on.copy(hours = listOf(available(at(TUESDAY, "19:00"), null))).nextRefresh(tuesdayEvening))
    }

    @Test
    fun `an exception without an end refreshes only when the state changes`() {
        val open = on.copy(hours = listOf(available(at(TUESDAY, "19:00"), null)) + on.hours)

        assertEquals(at(WEDNESDAY, "09:00"), open.nextRefresh(tuesdayEvening))
    }

    @Test
    fun `a Once rule refreshes when it starts`() {
        val call = on.copy(hours = listOf(available(at(TUESDAY, "21:00"), at(TUESDAY, "22:00"))) + on.hours)
        assertEquals(at(TUESDAY, "21:00"), call.nextRefresh(tuesdayEvening))
    }

    @Test
    fun `a Once rule that changes nothing refreshes when it ends, so that it is removed`() {
        val evening = on.copy(hours = listOf(available(at(TUESDAY, "20:00"), at(TUESDAY, "21:00"))) + hours(weekly(TUESDAY, intervals = listOf(interval("19:00", "23:00")))))
        assertEquals(at(TUESDAY, "21:00"), evening.nextRefresh(tuesdayEvening))
    }

    @Test
    fun `a rule with a span refreshes when it starts, so that its start is cleared`() {
        val rule = CallerRule(Callers.Unknown, CallerKind.PERSONAL, from = at(TUESDAY, "21:00"))
        assertEquals(at(TUESDAY, "21:00"), on.copy(rules = listOf(rule)).nextRefresh(tuesdayEvening))
    }

    @Test
    fun `in the hour repeated when daylight saving time ends, the alarm keeps the current offset`() {
        val prague = ZoneId.of("Europe/Prague")
        // Clocks go back from 03:00 summer time to 02:00 winter time on this night.
        val secondPass = LocalDateTime.of(2026, 10, 25, 2, 10).atZone(prague).withLaterOffsetAtOverlap().toInstant()
        val firstPass = LocalDateTime.of(2026, 10, 25, 2, 10).atZone(prague).withEarlierOffsetAtOverlap().toInstant()
        val next = LocalDateTime.of(2026, 10, 25, 2, 30)

        assertEquals(secondPass.plusSeconds(20 * 60), alarmTime(next, secondPass, prague))
        assertEquals(firstPass.plusSeconds(20 * 60), alarmTime(next, firstPass, prague))
    }

    @Test
    fun `a rule with a span refreshes when it ends, so that it is removed`() {
        val rule = CallerRule(Callers.Unknown, CallerKind.PERSONAL, until = at(TUESDAY, "21:00"))
        assertEquals(at(TUESDAY, "21:00"), on.copy(rules = listOf(rule)).nextRefresh(tuesdayEvening))
    }

    private val hour = 3_600_000L
    private val lastRefresh = Clock(wall = 1_791_000_000_000, sinceBoot = 5 * hour)

    /** A refresh [hours] after [previous] by the time since boot, whose wall clock moved [jump] more. */
    private fun refreshAfter(previous: Clock, hours: Long, jump: Long = 0, set: Boolean = false) =
        Clock(previous.wall + hours * hour + jump, previous.sinceBoot + hours * hour).judged(previous, set)

    @Test
    fun `a clock that kept pace with the time since boot tells what has ended`() {
        assertTrue(refreshAfter(lastRefresh, 2).second)
        // The network corrects the clock by seconds.
        assertTrue(refreshAfter(lastRefresh, 2, jump = 3_000).second)
    }

    @Test
    fun `a clock that jumped, or was set, tells nothing until it has kept pace for a day since`() {
        for ((jumped, _) in listOf(refreshAfter(lastRefresh, 1, jump = 48 * hour), refreshAfter(lastRefresh, 1, jump = -24 * hour), refreshAfter(lastRefresh, 1, set = true))) {
            assertFalse(refreshAfter(jumped, 0).second)
            val later = refreshAfter(jumped, 12)
            assertFalse(later.second)
            assertFalse(refreshAfter(later.first, 11).second)
            assertTrue(refreshAfter(later.first, 12).second)
        }
        assertFalse(refreshAfter(lastRefresh, 1, jump = 48 * hour).second)
    }

    @Test
    fun `the first refresh after a boot, or ever, cannot tell whether the clock is right, and the next one can`() {
        val (booted, trusted) = Clock(lastRefresh.wall + hour, sinceBoot = 60_000).judged(lastRefresh, set = false)
        assertFalse(trusted)
        assertTrue(refreshAfter(booted, 1).second)
        assertFalse(lastRefresh.judged(null, set = false).second)
    }

    @Test
    fun `a boot keeps the distrust of a jump, counting only the time the phone ran`() {
        val (jumped, _) = refreshAfter(lastRefresh, 1, set = true)
        val afterHours = refreshAfter(jumped, 10).first
        val (booted, trusted) = Clock(afterHours.wall + 5 * hour, sinceBoot = 60_000).judged(afterHours, set = false)

        assertFalse(trusted)
        assertFalse(refreshAfter(booted, 1).second)
        assertFalse(refreshAfter(booted, 13).second)
        assertTrue(refreshAfter(booted, 14).second)
    }
}
