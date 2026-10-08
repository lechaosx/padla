package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDateTime

class NotificationsTest {
    private val on = nineToFive(enabled = true)
    private val duringWork = at(WEDNESDAY, "10:00")
    private val evening = at(WEDNESDAY, "20:00")

    private fun Config.action(now: LocalDateTime) = toggleAction(this, globalState(now).duty, now)

    @Test
    fun `the toggle is named by what it does`() {
        assertEquals(null, on.copy(enabled = false).action(duringWork))
        assertEquals(R.string.calls_stop, on.action(duringWork))
        assertEquals(R.string.calls_allow, on.action(evening))
        assertEquals(R.string.calls_back, on.toggle(duringWork, Duty.WORK).action(duringWork))
        assertEquals(R.string.calls_back, on.toggle(evening, Duty.OFF).action(evening))
    }

    @Test
    fun `without a plan change, the toggle is named by its outcome or as switching back`() {
        val none = on.copy(hours = emptyList())
        val onCall = on.copy(hours = listOf(available(at(WEDNESDAY, "00:00"), at(WEDNESDAY, "00:00", week = 1))))
        val always = on.copy(hours = hours(weekly(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00")))))

        assertEquals(R.string.calls_allow, none.action(duringWork))
        assertEquals(R.string.calls_switch_back, none.toggle(duringWork, Duty.OFF).action(duringWork))
        assertEquals(R.string.calls_stop, onCall.action(duringWork))
        assertEquals(R.string.calls_switch_back, always.toggle(duringWork, Duty.WORK).action(duringWork))
    }
}
