package io.github.lechaosx.padla

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDateTime

class PolicyTest {
    private val work = 1
    private val personal = 2
    private val duringWork = at(WEDNESDAY, "10:00")
    private val evening = at(WEDNESDAY, "20:00")
    private val weekend = at(SATURDAY, "10:00")
    private val boss = "+420 777 000 111"
    private val stranger = "+420 608 000 222"
    private val digitsMatch = { a: String, b: String -> a.filter(Char::isDigit) == b.filter(Char::isDigit) }
    private val saturdayMorning = schedule(block(SATURDAY, intervals = listOf(interval("08:00", "12:00"))))

    private val on = Config(workSubId = work, enabled = true)

    /** Toggles as a user who sees the current state would. */
    private fun Config.toggleAt(now: LocalDateTime) = toggle(now, seen = globalState(now).duty)

    private fun Config.decideFor(number: String, now: LocalDateTime, known: Boolean = false, subId: Int? = work) =
        decide(this, work, subId, number, known, now, digitsMatch)

    @Test
    fun `nothing is rejected while Padla is off`() {
        assertEquals(Decision.PADLA_OFF, on.copy(enabled = false).decideFor(stranger, weekend))
    }

    @Test
    fun `calls on an unidentified SIM are allowed`() {
        assertEquals(Decision.SIM_UNKNOWN, on.decideFor(stranger, weekend, subId = null))
    }

    @Test
    fun `calls on another SIM are allowed`() {
        assertEquals(Decision.NOT_WORK_SIM, on.decideFor(stranger, weekend, subId = personal))
    }

    @Test
    fun `work calls ring during working hours`() {
        val decision = on.decideFor(stranger, duringWork)

        assertEquals(Decision.WORK, decision)
        assertFalse(decision.reject)
    }

    @Test
    fun `work calls are rejected off duty`() {
        val decision = on.decideFor(stranger, weekend)

        assertEquals(Decision.OFF_DUTY, decision)
        assertTrue(decision.reject)
    }

    @Test
    fun `contacts follow working hours by default`() {
        assertEquals(Decision.OFF_DUTY, on.decideFor(boss, weekend, known = true))
    }

    @Test
    fun `an always-allowed number rings off duty`() {
        val config = on.copy(numbers = listOf(NumberRule("+420777000111", availability = Availability(Mode.ALWAYS_ALLOWED))))

        assertEquals(Decision.NUMBER_ALWAYS_ALLOWED, config.decideFor(boss, weekend))
        assertEquals(Decision.OFF_DUTY, config.decideFor(stranger, weekend))
    }

    @Test
    fun `a number's own hours replace the global hours`() {
        val config = on.copy(numbers = listOf(NumberRule(boss, availability = Availability(Mode.OWN_HOURS, saturdayMorning))))

        assertEquals(Decision.NUMBER_OWN_HOURS, config.decideFor(boss, weekend))
        val outside = config.decideFor(boss, duringWork)
        assertEquals(Decision.NUMBER_OUTSIDE_OWN_HOURS, outside)
        assertTrue(outside.reject)
    }

    @Test
    fun `contacts can always be allowed`() {
        val config = on.copy(contacts = Availability(Mode.ALWAYS_ALLOWED))

        assertEquals(Decision.CONTACT_ALWAYS_ALLOWED, config.decideFor(boss, weekend, known = true))
        assertEquals(Decision.OFF_DUTY, config.decideFor(stranger, weekend, known = false))
    }

    @Test
    fun `unknown numbers can have their own hours`() {
        val config = on.copy(unknownNumbers = Availability(Mode.OWN_HOURS, saturdayMorning))

        assertEquals(Decision.UNKNOWN_OWN_HOURS, config.decideFor(stranger, weekend))
        assertEquals(Decision.UNKNOWN_OUTSIDE_OWN_HOURS, config.decideFor(stranger, duringWork))
        assertEquals(Decision.WORK, config.decideFor(boss, duringWork, known = true))
    }

    @Test
    fun `an always-rejected number is rejected during working hours`() {
        val config = on.copy(numbers = listOf(NumberRule(boss, availability = Availability(Mode.ALWAYS_REJECTED))))

        val decision = config.decideFor(boss, duringWork)
        assertEquals(Decision.NUMBER_ALWAYS_REJECTED, decision)
        assertTrue(decision.reject)
        assertEquals(Decision.WORK, config.decideFor(stranger, duringWork))
    }

    @Test
    fun `contacts and unknown numbers can always be rejected`() {
        val config = on.copy(contacts = Availability(Mode.ALWAYS_REJECTED), unknownNumbers = Availability(Mode.ALWAYS_REJECTED))

        assertEquals(Decision.CONTACT_ALWAYS_REJECTED, config.decideFor(boss, duringWork, known = true))
        assertEquals(Decision.UNKNOWN_ALWAYS_REJECTED, config.decideFor(stranger, duringWork))
        assertTrue(Decision.CONTACT_ALWAYS_REJECTED.reject)
        assertTrue(Decision.UNKNOWN_ALWAYS_REJECTED.reject)
    }

    @Test
    fun `an always-allowed number beats its group's always-rejected rule`() {
        val config = on.copy(
            contacts = Availability(Mode.ALWAYS_REJECTED),
            numbers = listOf(NumberRule(boss, availability = Availability(Mode.ALWAYS_ALLOWED))),
        )

        assertEquals(Decision.NUMBER_ALWAYS_ALLOWED, config.decideFor(boss, duringWork, known = true))
    }

    @Test
    fun `an always-rejected rule takes precedence over overtime`() {
        val config = on.copy(contacts = Availability(Mode.ALWAYS_REJECTED)).toggleAt(evening)

        assertEquals(Duty.OVERTIME, config.globalState(evening).duty)
        assertEquals(Decision.CONTACT_ALWAYS_REJECTED, config.decideFor(boss, evening, known = true))
    }

    @Test
    fun `withheld numbers count as unknown and match no number rule`() {
        val config = on.copy(
            unknownNumbers = Availability(Mode.ALWAYS_ALLOWED),
            numbers = listOf(NumberRule(boss, availability = Availability(Mode.OWN_HOURS, schedule()))),
        )

        assertEquals(Decision.UNKNOWN_ALWAYS_ALLOWED, decide(config, work, work, "", false, weekend) { _, _ -> true })
    }

    @Test
    fun `a number rule beats the caller's group`() {
        val config = on.copy(
            contacts = Availability(Mode.ALWAYS_ALLOWED),
            numbers = listOf(NumberRule(boss, availability = Availability(Mode.WORKING_HOURS))),
        )

        assertEquals(Decision.OFF_DUTY, config.decideFor(boss, weekend, known = true))
    }

    @Test
    fun `the global state follows the schedule`() {
        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), on.globalState(duringWork))
        assertEquals(GlobalState(Duty.OFF, until = at(MONDAY, "09:00", week = 1)), on.globalState(weekend))
    }

    @Test
    fun `stopping work early is a break until working hours end`() {
        val stopped = on.toggleAt(duringWork)

        assertEquals(GlobalState(Duty.BREAK, until = at(WEDNESDAY, "17:00")), stopped.globalState(duringWork))
        val decision = stopped.decideFor(stranger, duringWork)
        assertEquals(Decision.BREAK, decision)
        assertTrue(decision.reject)
        assertEquals(GlobalState(Duty.OFF, until = at(THURSDAY, "09:00")), stopped.globalState(at(WEDNESDAY, "17:00")))
    }

    @Test
    fun `overtime lasts until working hours start`() {
        val overtime = on.toggleAt(evening)

        assertEquals(GlobalState(Duty.OVERTIME, until = at(THURSDAY, "09:00")), overtime.globalState(evening))
        assertEquals(Decision.OVERTIME, overtime.decideFor(stranger, evening))
        assertEquals(GlobalState(Duty.WORK, until = at(THURSDAY, "17:00")), overtime.globalState(at(THURSDAY, "09:00")))
    }

    @Test
    fun `toggling an override again cancels it`() {
        val cancelled = on.toggleAt(evening).toggleAt(at(WEDNESDAY, "21:00"))

        assertEquals(on.globalState(at(WEDNESDAY, "21:00")), cancelled.globalState(at(WEDNESDAY, "21:00")))
    }

    @Test
    fun `an expired override is ignored`() {
        val stopped = on.toggleAt(at(FRIDAY, "16:00"))
        val monday = at(MONDAY, "10:00", week = 1)

        assertEquals(GlobalState(Duty.WORK, until = at(MONDAY, "17:00", week = 1)), stopped.globalState(monday))
        assertEquals(Decision.WORK, stopped.decideFor(stranger, monday))
        assertEquals(Duty.BREAK, stopped.toggleAt(monday).globalState(monday).duty)
    }

    @Test
    fun `a toggle for a state that has since changed does nothing`() {
        assertEquals(on, on.toggle(at(WEDNESDAY, "17:00"), seen = Duty.WORK))
        assertEquals(on, on.toggle(evening, seen = Duty.BREAK))
        assertEquals(on, on.toggle(evening, seen = Duty.INACTIVE))
    }

    @Test
    fun `toggling while Padla is off switches it on`() {
        val switchedOn = on.copy(enabled = false).toggleAt(duringWork)

        assertEquals(on, switchedOn)
        assertEquals(Duty.WORK, switchedOn.globalState(duringWork).duty)
    }

    @Test
    fun `the global state is inactive while Padla is off`() {
        assertEquals(GlobalState(Duty.INACTIVE, until = null), on.copy(enabled = false).globalState(duringWork))
    }

    @Test
    fun `rules take precedence over an override`() {
        val config = on.copy(numbers = listOf(NumberRule(boss, availability = Availability(Mode.ALWAYS_ALLOWED)))).toggleAt(duringWork)

        assertEquals(Decision.NUMBER_ALWAYS_ALLOWED, config.decideFor(boss, duringWork))
    }

    @Test
    fun `an override needs a schedule that changes`() {
        val never = on.copy(hours = schedule())

        assertEquals(never, never.toggleAt(duringWork))
    }

    @Test
    fun `configuration survives serialization`() {
        val config = on.copy(
            hours = schedule(
                block(MONDAY, WEDNESDAY, intervals = listOf(interval("08:00", "12:00"), interval("22:00", "02:00"))),
                block(WEDNESDAY, intervals = listOf(interval("13:00", "13:00"))),
            ),
            contacts = Availability(Mode.OWN_HOURS, saturdayMorning),
            numbers = listOf(NumberRule(boss, "Boss", Availability(Mode.ALWAYS_ALLOWED))),
        ).toggleAt(duringWork)

        assertEquals(config, Json.decodeFromString(Config.serializer(), Json.encodeToString(Config.serializer(), config)))
    }
}
