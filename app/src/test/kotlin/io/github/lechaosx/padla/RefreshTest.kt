package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class RefreshTest {
    private val tuesdayEvening = LocalDateTime.of(2026, 10, 6, 19, 40)
    private val tuesdayMidnight = LocalDateTime.of(2026, 10, 7, 0, 0)

    @Test
    fun `a time shown on the current day needs no refresh before the state changes`() {
        val until = tuesdayEvening.withHour(22)
        assertEquals(until, nextRefresh(tuesdayEvening, until, until))
    }

    @Test
    fun `a time shown on another day refreshes at midnight, so that it loses its weekday on its day`() {
        val wednesdayMorning = tuesdayEvening.plusDays(1).withHour(8)
        assertEquals(tuesdayMidnight, nextRefresh(tuesdayEvening, wednesdayMorning, wednesdayMorning))
        assertEquals(tuesdayMidnight, nextRefresh(tuesdayEvening, wednesdayMorning, wednesdayMorning.plusDays(1)))
    }

    @Test
    fun `a state change before midnight comes first`() {
        val until = tuesdayEvening.withHour(22)
        assertEquals(until, nextRefresh(tuesdayEvening, until, until.plusDays(1)))
    }

    @Test
    fun `a state that never changes needs no refresh`() {
        assertNull(nextRefresh(tuesdayEvening, null, null))
    }
}
