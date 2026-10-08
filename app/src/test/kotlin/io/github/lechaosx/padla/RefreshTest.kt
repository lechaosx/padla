package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
