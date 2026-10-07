package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDateTime

class PolicyTest {
    private val work = 1
    private val personal = 2
    private val mixed = 3
    private val unseen = 4
    private val duringWork = at(WEDNESDAY, "10:00")
    private val evening = at(WEDNESDAY, "20:00")
    private val weekend = at(SATURDAY, "10:00")
    private val boss = "+420 777 000 111"
    private val stranger = "+420 608 000 222"
    private val digitsMatch = { a: String, b: String -> a.filter(Char::isDigit) == b.filter(Char::isDigit) }
    private val saturdayMorning = schedule(block(SATURDAY, intervals = listOf(interval("08:00", "12:00"))))

    private val on = Config(
        sims = listOf(SimCard(work, SimRole.WORK), SimCard(personal, SimRole.PERSONAL), SimCard(mixed, SimRole.MIXED)),
        enabled = true,
    )

    private fun rule(callers: Callers, kind: CallerKind, hours: Schedule = Schedule.DEFAULT) = CallerRule(callers, kind, hours)

    private fun available(from: LocalDateTime, until: LocalDateTime) = Override(available = true, from, until)

    private fun unavailable(from: LocalDateTime, until: LocalDateTime) = Override(available = false, from, until)

    private val mondayMorning = at(MONDAY, "08:00")
    private val wednesdayEvening = available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00"))

    /** Unavailable from Monday morning to Friday evening. */
    private val vacation = unavailable(at(MONDAY, "00:00"), at(FRIDAY, "23:00"))

    /** Toggles as a user who sees the current state would. */
    private fun Config.toggleAt(now: LocalDateTime) = toggle(now, seen = globalState(now).duty)

    private fun Config.verdictFor(number: String, now: LocalDateTime, known: Boolean = false, subId: Int? = work, labels: Set<String> = emptySet()) =
        decide(this, subId, number, Caller(known, labels = labels), now, digitsMatch)

    private fun Config.decideFor(number: String, now: LocalDateTime, known: Boolean = false, subId: Int? = work, labels: Set<String> = emptySet()) =
        verdictFor(number, now, known, subId, labels).decision

    @Test
    fun `nothing is rejected while Padla is off`() {
        assertEquals(Decision.PADLA_OFF, on.copy(enabled = false).decideFor(stranger, weekend))
    }

    @Test
    fun `calls on an unidentified SIM are allowed`() {
        assertEquals(Decision.SIM_UNKNOWN, on.decideFor(stranger, weekend, subId = null))
    }

    @Test
    fun `calls on a personal SIM are never screened, whatever the rules`() {
        val config = on.copy(rules = listOf(rule(Callers.Number(stranger), CallerKind.BLOCKED), rule(Callers.Unknown, CallerKind.BLOCKED)))

        assertEquals(Verdict(Decision.PERSONAL_SIM), config.verdictFor(stranger, duringWork, subId = personal))
    }

    @Test
    fun `calls on a SIM without a role are allowed`() {
        assertEquals(Decision.NEW_SIM, on.decideFor(stranger, weekend, subId = unseen))
        assertEquals(Decision.NEW_SIM, on.copy(sims = on.sims + SimCard(unseen, role = null)).decideFor(stranger, weekend, subId = unseen))
    }

    @Test
    fun `everyone else is a work caller on a work SIM`() {
        assertEquals(Verdict(Decision.OFF_DUTY), on.verdictFor(stranger, weekend))
        assertEquals(Verdict(Decision.WORK), on.verdictFor(boss, duringWork, known = true))
    }

    @Test
    fun `everyone else is a personal caller on a mixed SIM`() {
        assertEquals(Verdict(Decision.PERSONAL), on.verdictFor(stranger, weekend, subId = mixed))
        assertEquals(Verdict(Decision.PERSONAL), on.verdictFor(boss, weekend, subId = mixed, known = true, labels = setOf("Family")))
    }

    @Test
    fun `the first rule that matches decides`() {
        val config = on.copy(
            rules = listOf(
                rule(Callers.Number(boss), CallerKind.PERSONAL),
                rule(Callers.Label("Clients"), CallerKind.WORK),
                rule(Callers.Contacts, CallerKind.BLOCKED),
                rule(Callers.Label("Family"), CallerKind.PERSONAL),
                rule(Callers.Unknown, CallerKind.BLOCKED),
            ),
        )

        assertEquals(Verdict(Decision.PERSONAL, Callers.Number(boss)), config.verdictFor(boss, weekend, known = true, labels = setOf("Clients")))
        assertEquals(Verdict(Decision.OFF_DUTY, Callers.Label("Clients")), config.verdictFor("+420 111", weekend, known = true, labels = setOf("Family", "Clients")))
        assertEquals(Verdict(Decision.BLOCKED, Callers.Contacts), config.verdictFor("+420 111", weekend, known = true, labels = setOf("Family")))
        assertEquals(Verdict(Decision.BLOCKED, Callers.Unknown), config.verdictFor(stranger, duringWork))
    }

    @Test
    fun `a rule lower in the list decides only for callers the rules above miss`() {
        val config = on.copy(rules = listOf(rule(Callers.Contacts, CallerKind.WORK), rule(Callers.Number(boss), CallerKind.PERSONAL)))

        assertEquals(Verdict(Decision.OFF_DUTY, Callers.Contacts), config.verdictFor(boss, weekend, known = true))
        assertEquals(Verdict(Decision.PERSONAL, Callers.Number(boss)), config.verdictFor(boss, weekend, known = false))
    }

    @Test
    fun `on a mixed SIM, a work rule makes callers work callers`() {
        val config = on.copy(rules = listOf(rule(Callers.Label("Clients"), CallerKind.WORK), rule(Callers.Unknown, CallerKind.WORK)))

        assertEquals(Decision.OFF_DUTY, config.decideFor(boss, weekend, subId = mixed, known = true, labels = setOf("Clients")))
        assertEquals(Decision.OFF_DUTY, config.decideFor(stranger, weekend, subId = mixed))
        assertEquals(Decision.PERSONAL, config.decideFor(boss, weekend, subId = mixed, known = true))
    }

    @Test
    fun `rules are shared by all work and mixed SIMs`() {
        val config = on.copy(rules = listOf(rule(Callers.Number(boss), CallerKind.BLOCKED)))

        assertEquals(Decision.BLOCKED, config.decideFor(boss, duringWork, subId = work))
        assertEquals(Decision.BLOCKED, config.decideFor(boss, duringWork, subId = mixed))
    }

    @Test
    fun `a contact rule decides for every number of its contact`() {
        val config = on.copy(rules = listOf(rule(Callers.Contact("jana", "Jana"), CallerKind.PERSONAL)))
        val jana = Caller(known = true, contacts = setOf("jana"))

        assertEquals(Verdict(Decision.PERSONAL, Callers.Contact("jana", "Jana")), decide(config, work, boss, jana, weekend, digitsMatch))
        assertEquals(Verdict(Decision.PERSONAL, Callers.Contact("jana", "Jana")), decide(config, work, stranger, jana, weekend, digitsMatch))
        assertEquals(Verdict(Decision.OFF_DUTY), config.verdictFor(boss, weekend, known = true))
    }

    @Test
    fun `numbers match by the number matcher`() {
        val config = on.copy(rules = listOf(rule(Callers.Number("+420777000111"), CallerKind.PERSONAL)))

        assertEquals(Decision.PERSONAL, config.decideFor(boss, weekend))
        assertEquals(Decision.OFF_DUTY, config.decideFor(stranger, weekend))
    }

    @Test
    fun `withheld numbers count as unknown and match no number rule`() {
        val config = on.copy(rules = listOf(rule(Callers.Number(boss), CallerKind.BLOCKED), rule(Callers.Unknown, CallerKind.PERSONAL)))

        assertEquals(Verdict(Decision.PERSONAL, Callers.Unknown), decide(config, work, "", Caller(known = false), weekend) { _, _ -> true })
    }

    @Test
    fun `personal callers always ring and blocked ones never do`() {
        val config = on.copy(rules = listOf(rule(Callers.Number(boss), CallerKind.PERSONAL), rule(Callers.Number(stranger), CallerKind.BLOCKED)))

        for (now in listOf(duringWork, weekend)) {
            assertFalse(config.decideFor(boss, now).reject)
            assertTrue(config.decideFor(stranger, now).reject)
        }
        assertTrue(config.toggleAt(evening).decideFor(stranger, evening).reject)
        assertFalse(config.toggleAt(duringWork).decideFor(boss, duringWork).reject)
    }

    @Test
    fun `work callers follow a break and overtime`() {
        val config = on.copy(rules = listOf(rule(Callers.Contacts, CallerKind.WORK)))

        assertEquals(Decision.BREAK, config.toggleAt(duringWork).decideFor(boss, duringWork, known = true))
        assertEquals(Decision.OVERTIME, config.toggleAt(evening).decideFor(boss, evening, known = true))
    }

    @Test
    fun `work callers with own hours ring only during them, whatever the state`() {
        val config = on.copy(rules = listOf(rule(Callers.Number(boss), CallerKind.WORK_OWN_HOURS, saturdayMorning)))

        assertEquals(Verdict(Decision.OWN_HOURS, Callers.Number(boss)), config.verdictFor(boss, weekend))
        assertEquals(Verdict(Decision.OUTSIDE_OWN_HOURS, Callers.Number(boss)), config.verdictFor(boss, duringWork))
        assertTrue(Decision.OUTSIDE_OWN_HOURS.reject)
        assertEquals(Decision.OUTSIDE_OWN_HOURS, config.toggleAt(evening).decideFor(boss, evening))
        assertEquals(Decision.OWN_HOURS, on.copy(hours = saturdayMorning, rules = config.rules).toggleAt(weekend).decideFor(boss, weekend))
    }

    @Test
    fun `own hours stay stored while the rule is of another kind`() {
        val config = on.copy(rules = listOf(rule(Callers.Number(boss), CallerKind.WORK, saturdayMorning)))

        assertEquals(Decision.WORK, config.decideFor(boss, duringWork))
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
    fun `work calls keep ringing from overtime through the next working hours`() {
        assertEquals(at(THURSDAY, "17:00"), on.toggleAt(evening).fateChange(evening))
    }

    @Test
    fun `work calls stay rejected from a break through the time outside working hours`() {
        assertEquals(at(THURSDAY, "09:00"), on.toggleAt(duringWork).fateChange(duringWork))
    }

    @Test
    fun `a pause between intervals changes the fate of work calls`() {
        val split = on.copy(hours = schedule(block(WEDNESDAY, intervals = listOf(interval("08:00", "12:00"), interval("12:30", "16:30")))))

        assertEquals(at(WEDNESDAY, "12:00"), split.fateChange(duringWork))
        assertEquals(at(WEDNESDAY, "12:30"), split.fateChange(at(WEDNESDAY, "12:10")))
    }

    @Test
    fun `the fate of work calls follows working hours over midnight`() {
        val night = on.copy(hours = schedule(block(SATURDAY, intervals = listOf(interval("22:00", "02:00")))))

        assertEquals(at(SUNDAY, "02:00"), night.fateChange(at(SATURDAY, "23:00")))
        assertEquals(at(SUNDAY, "02:00"), night.toggleAt(at(SATURDAY, "20:00")).fateChange(at(SATURDAY, "20:00")))
    }

    @Test
    fun `work calls that always ring, or while Padla is off, never change their fate`() {
        val always = on.copy(hours = schedule(block(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00")))))

        assertNull(always.fateChange(duringWork))
        assertNull(on.copy(enabled = false).fateChange(duringWork))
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
    fun `an override needs a schedule that changes`() {
        val never = on.copy(hours = schedule())

        assertEquals(never, never.toggleAt(duringWork))
    }

    @Test
    fun `switching Padla on keeps the overrides`() {
        val planned = on.copy(enabled = false, overrides = listOf(vacation))

        assertEquals(listOf(vacation), planned.toggleAt(duringWork).overrides)
    }

    @Test
    fun `toggling makes an override from now until the schedule next changes, and toggling back removes it`() {
        val stopped = on.toggleAt(duringWork)

        assertEquals(listOf(unavailable(duringWork, at(WEDNESDAY, "17:00")).copy(id = 1)), stopped.overrides)
        assertEquals(emptyList<Override>(), stopped.toggleAt(at(WEDNESDAY, "11:00")).overrides)
    }

    @Test
    fun `an override that a toggle makes starts on the minute`() {
        val stopped = on.toggleAt(duringWork.plusSeconds(30))

        assertEquals(duringWork, stopped.overrides.single().from)
    }

    @Test
    fun `an unavailable override is a break in working hours and leaves the time outside them clocked out`() {
        val config = on.copy(overrides = listOf(unavailable(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "20:00"))))

        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "12:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.BREAK, until = at(WEDNESDAY, "17:00")), config.globalState(at(WEDNESDAY, "12:00")))
        assertEquals(GlobalState(Duty.OFF, until = at(THURSDAY, "09:00")), config.globalState(at(WEDNESDAY, "17:00")))
        assertEquals(Decision.BREAK, config.decideFor(stranger, at(WEDNESDAY, "13:00")))
    }

    @Test
    fun `an available override is overtime outside working hours and leaves them work`() {
        val config = on.copy(overrides = listOf(available(at(WEDNESDAY, "16:00"), at(WEDNESDAY, "21:00"))))

        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.OVERTIME, until = at(WEDNESDAY, "21:00")), config.globalState(at(WEDNESDAY, "17:00")))
        assertEquals(GlobalState(Duty.OFF, until = at(THURSDAY, "09:00")), config.globalState(at(WEDNESDAY, "21:00")))
    }

    @Test
    fun `an override covers its start but not its end`() {
        val config = on.copy(overrides = listOf(available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "19:00"))))

        assertEquals(Duty.OFF, config.globalState(at(WEDNESDAY, "17:59")).duty)
        assertEquals(Duty.OVERTIME, config.globalState(at(WEDNESDAY, "18:00")).duty)
        assertEquals(Duty.OFF, config.globalState(at(WEDNESDAY, "19:00")).duty)
    }

    @Test
    fun `the shortest override covering a moment wins, and the longer one goes on after it`() {
        val evening = available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00"))
        val config = on.copy(overrides = listOf(evening, vacation))

        assertEquals(evening, config.overrides.inForce(at(WEDNESDAY, "19:00")))
        assertEquals(vacation, config.overrides.inForce(at(WEDNESDAY, "20:00")))
        assertEquals(GlobalState(Duty.BREAK, until = at(WEDNESDAY, "17:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.OFF, until = at(WEDNESDAY, "18:00")), config.globalState(at(WEDNESDAY, "17:00")))
        assertEquals(GlobalState(Duty.OVERTIME, until = at(WEDNESDAY, "20:00")), config.globalState(at(WEDNESDAY, "19:00")))
        assertEquals(GlobalState(Duty.OFF, until = at(THURSDAY, "09:00")), config.globalState(at(WEDNESDAY, "20:00")))
        assertEquals(Duty.BREAK, config.globalState(at(THURSDAY, "10:00")).duty)
    }

    @Test
    fun `overrides nest at any depth`() {
        val afternoon = available(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "18:00"))
        val meeting = unavailable(at(WEDNESDAY, "14:00"), at(WEDNESDAY, "15:00"))
        val config = on.copy(overrides = listOf(meeting, vacation, afternoon))

        assertEquals(Duty.BREAK, config.globalState(at(WEDNESDAY, "11:00")).duty)
        assertEquals(Duty.WORK, config.globalState(at(WEDNESDAY, "13:00")).duty)
        assertEquals(Duty.BREAK, config.globalState(at(WEDNESDAY, "14:30")).duty)
        assertEquals(Duty.WORK, config.globalState(at(WEDNESDAY, "15:00")).duty)
        assertEquals(Duty.OVERTIME, config.globalState(at(WEDNESDAY, "17:30")).duty)
        assertEquals(Duty.OFF, config.globalState(at(WEDNESDAY, "18:00")).duty)
    }

    @Test
    fun `of overrides as long as each other, the newer one wins`() {
        val older = available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00")).copy(id = 1)
        val newer = unavailable(at(WEDNESDAY, "19:00"), at(WEDNESDAY, "21:00")).copy(id = 2)

        assertEquals(newer, listOf(older, newer).inForce(at(WEDNESDAY, "19:30")))
        assertEquals(newer, listOf(newer, older).inForce(at(WEDNESDAY, "19:30")))
    }

    @Test
    fun `the state lasts across boundaries of overrides that change nothing`() {
        val config = on.copy(overrides = listOf(available(at(WEDNESDAY, "10:30"), at(WEDNESDAY, "11:00"))))

        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), config.globalState(duringWork))
    }

    @Test
    fun `an override decides also when the working hours never change`() {
        val config = on.copy(hours = schedule(), overrides = listOf(available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00"))))

        assertEquals(GlobalState(Duty.OFF, until = at(WEDNESDAY, "18:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.OVERTIME, until = at(WEDNESDAY, "20:00")), config.globalState(at(WEDNESDAY, "19:00")))
        assertEquals(GlobalState(Duty.OFF, until = null), config.globalState(at(WEDNESDAY, "20:00")))
    }

    @Test
    fun `work calls stay rejected through a vacation until an override inside it allows them`() {
        val config = on.copy(overrides = listOf(vacation, available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00"))))

        assertEquals(at(WEDNESDAY, "18:00"), config.fateChange(at(TUESDAY, "10:00")))
        assertEquals(at(WEDNESDAY, "20:00"), config.fateChange(at(WEDNESDAY, "19:00")))
        assertEquals(at(MONDAY, "09:00", week = 1), config.fateChange(at(WEDNESDAY, "20:00")))
    }

    @Test
    fun `work calls ring until a planned override stops them`() {
        val config = on.copy(overrides = listOf(unavailable(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "13:00"))))

        assertEquals(at(WEDNESDAY, "12:00"), config.fateChange(duringWork))
        assertEquals(at(WEDNESDAY, "13:00"), config.fateChange(at(WEDNESDAY, "12:30")))
    }

    @Test
    fun `toggling during a longer override flips the state until the schedule next changes, and the override goes on after`() {
        val config = on.copy(overrides = listOf(vacation))

        val working = config.toggleAt(duringWork)
        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), working.globalState(duringWork))
        assertEquals(Duty.BREAK, working.globalState(at(THURSDAY, "10:00")).duty)

        val overtime = config.toggleAt(evening)
        assertEquals(GlobalState(Duty.OVERTIME, until = at(THURSDAY, "09:00")), overtime.globalState(evening))
        assertEquals(Duty.BREAK, overtime.globalState(at(THURSDAY, "09:00")).duty)
    }

    @Test
    fun `toggling ends the overrides in force that end before the schedule next changes`() {
        val call = available(at(WEDNESDAY, "13:00"), at(WEDNESDAY, "13:30"))
        val config = on.copy(overrides = listOf(vacation, call))

        val stopped = config.toggleAt(at(WEDNESDAY, "13:10"))

        assertEquals(listOf(vacation), stopped.overrides)
        assertEquals(Duty.BREAK, stopped.globalState(at(WEDNESDAY, "13:10")).duty)
    }

    @Test
    fun `toggling removes only the overrides that decide, so a longer one inside the working hours stays`() {
        val morning = unavailable(at(WEDNESDAY, "09:00"), at(WEDNESDAY, "12:00"))
        val call = available(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "10:30"))

        val stopped = on.copy(overrides = listOf(morning, call)).toggleAt(at(WEDNESDAY, "10:10"))

        assertEquals(listOf(morning), stopped.overrides)
        assertEquals(GlobalState(Duty.BREAK, until = at(WEDNESDAY, "12:00")), stopped.globalState(at(WEDNESDAY, "10:10")))
    }

    @Test
    fun `toggling keeps overrides planned for later`() {
        val later = unavailable(at(WEDNESDAY, "15:00"), at(WEDNESDAY, "16:00"))
        val stopped = on.copy(overrides = listOf(later)).toggleAt(duringWork)

        assertEquals(listOf(later, unavailable(duringWork, at(WEDNESDAY, "17:00")).copy(id = 1)), stopped.overrides)
        assertEquals(listOf(later), stopped.toggleAt(at(WEDNESDAY, "11:00")).overrides)
    }

    @Test
    fun `an override can end even when the working hours never change`() {
        val config = on.copy(hours = schedule(), overrides = listOf(available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00"))))

        assertEquals(Duty.OFF, config.toggleAt(at(WEDNESDAY, "19:00")).globalState(at(WEDNESDAY, "19:00")).duty)
    }

    @Test
    fun `a rule with a span decides only within it, and calls outside it go on to the next rule`() {
        val tonight = rule(Callers.Number(boss), CallerKind.PERSONAL).copy(from = at(WEDNESDAY, "18:00"), until = at(WEDNESDAY, "21:00"))
        val config = on.copy(rules = listOf(tonight, rule(Callers.Unknown, CallerKind.BLOCKED)))

        assertEquals(Verdict(Decision.BLOCKED, Callers.Unknown), config.verdictFor(boss, at(WEDNESDAY, "17:59")))
        assertEquals(Verdict(Decision.PERSONAL, Callers.Number(boss)), config.verdictFor(boss, at(WEDNESDAY, "18:00")))
        assertEquals(Verdict(Decision.BLOCKED, Callers.Unknown), config.verdictFor(boss, at(WEDNESDAY, "21:00")))
        assertEquals(Verdict(Decision.OFF_DUTY), config.verdictFor(boss, at(WEDNESDAY, "21:00"), known = true))
    }

    @Test
    fun `a rule with only one end of a span is open on the other`() {
        val until = rule(Callers.Number(boss), CallerKind.PERSONAL).copy(until = at(WEDNESDAY, "21:00"))
        val from = rule(Callers.Number(boss), CallerKind.PERSONAL).copy(from = at(WEDNESDAY, "18:00"))

        assertEquals(Decision.PERSONAL, on.copy(rules = listOf(until)).decideFor(boss, at(MONDAY, "20:00")))
        assertEquals(Decision.OFF_DUTY, on.copy(rules = listOf(until)).decideFor(boss, at(WEDNESDAY, "21:00")))
        assertEquals(Decision.OFF_DUTY, on.copy(rules = listOf(from)).decideFor(boss, at(WEDNESDAY, "17:00")))
        assertEquals(Decision.PERSONAL, on.copy(rules = listOf(from)).decideFor(boss, at(SATURDAY, "20:00", week = 4)))
    }

    @Test
    fun `expired overrides and rules are removed, started rules lose their start, and the rest are kept`() {
        val past = unavailable(at(MONDAY, "10:00"), at(MONDAY, "11:00"))
        val current = available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "21:00"))
        val upcoming = unavailable(at(FRIDAY, "12:00"), at(FRIDAY, "13:00"))
        val always = rule(Callers.Unknown, CallerKind.BLOCKED)
        val ended = rule(Callers.Number(boss), CallerKind.PERSONAL).copy(until = at(WEDNESDAY, "20:00"))
        val ending = rule(Callers.Number(stranger), CallerKind.PERSONAL).copy(until = at(WEDNESDAY, "21:00"))
        val pending = rule(Callers.Contacts, CallerKind.PERSONAL).copy(from = at(FRIDAY, "12:00"))
        val started = rule(Callers.Label("Family"), CallerKind.PERSONAL).copy(from = at(WEDNESDAY, "19:00"), until = at(WEDNESDAY, "22:00"))
        val config = on.copy(overrides = listOf(past, current, upcoming), rules = listOf(ended, ending, pending, started, always))

        assertEquals(
            on.copy(overrides = listOf(current, upcoming), rules = listOf(ending, pending, started.copy(from = null), always)),
            config.withoutPast(at(WEDNESDAY, "20:00")),
        )
    }

    @Test
    fun `overrides that overlap nothing are not covered`() {
        assertEquals(
            List(2) { Cover(emptyList(), whole = false) },
            listOf(wednesdayEvening, unavailable(at(WEDNESDAY, "20:00"), at(WEDNESDAY, "21:00"))).covers(mondayMorning),
        )
    }

    @Test
    fun `a shorter override inside a longer one takes part of it`() {
        assertEquals(listOf(Cover(listOf(1), whole = false), Cover(emptyList(), whole = false)), listOf(vacation, wednesdayEvening).covers(mondayMorning))
    }

    @Test
    fun `a duplicate leaves the older one nothing`() {
        val duplicates = listOf(wednesdayEvening.copy(id = 1), wednesdayEvening.copy(id = 2))
        assertEquals(listOf(Cover(listOf(1), whole = true), Cover(emptyList(), whole = false)), duplicates.covers(mondayMorning))
    }

    @Test
    fun `shorter overrides that together span a longer one leave it nothing`() {
        val first = unavailable(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "19:00"))
        val second = available(at(WEDNESDAY, "18:30"), at(WEDNESDAY, "20:00"))
        val gap = available(at(WEDNESDAY, "19:30"), at(WEDNESDAY, "20:00"))

        assertEquals(Cover(listOf(1, 2), whole = true), listOf(wednesdayEvening, first, second).covers(mondayMorning)[0])
        assertEquals(Cover(listOf(1, 2), whole = false), listOf(wednesdayEvening, first, gap).covers(mondayMorning)[0])
    }

    @Test
    fun `an override in force counts only what is left of it`() {
        val rest = available(at(WEDNESDAY, "19:00"), at(WEDNESDAY, "20:00"))

        assertEquals(Cover(listOf(1), whole = false), listOf(wednesdayEvening, rest).covers(at(WEDNESDAY, "18:30"))[0])
        assertEquals(Cover(listOf(1), whole = true), listOf(wednesdayEvening, rest).covers(at(WEDNESDAY, "19:00"))[0])
    }
}
