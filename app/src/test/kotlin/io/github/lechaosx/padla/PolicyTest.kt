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
    private val saturdayMorning = weekly(SATURDAY, intervals = listOf(interval("08:00", "12:00")))

    private val on = Config(
        sims = listOf(SimCard(work, SimRole.WORK), SimCard(personal, SimRole.PERSONAL), SimCard(mixed, SimRole.MIXED)),
        enabled = true,
        hours = listOf(HourRule(NINE_TO_FIVE, id = 1)),
    )

    private fun rule(callers: Callers, kind: CallerKind, hours: List<Weekly> = listOf(NINE_TO_FIVE)) = CallerRule(callers, kind, hours)

    /** The weekdays nine to five of [on], below the [once] rules. */
    private fun Config.with(vararg once: HourRule) = copy(hours = once.toList() + hours)

    private val mondayMorning = at(MONDAY, "08:00")
    private val wednesdayEvening = available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00"))

    /** Unavailable from Monday morning to Friday evening. */
    private val vacation = unavailable(at(MONDAY, "00:00"), at(FRIDAY, "23:00"))

    /** Toggles as a user who sees the current state would. */
    private fun Config.toggleAt(now: LocalDateTime) = toggle(now, seen = globalState(now).duty)

    private fun Config.verdictFor(number: String, now: LocalDateTime, known: Boolean = false, subId: Int? = work, labels: Set<String> = emptySet()) =
        decide(this, Readiness.READY, subId, number, Caller(known, labels = labels), now, digitsMatch)

    private fun Config.decideFor(number: String, now: LocalDateTime, known: Boolean = false, subId: Int? = work, labels: Set<String> = emptySet()) =
        verdictFor(number, now, known, subId, labels).decision

    @Test
    fun `nothing is rejected while Padla is off`() {
        assertEquals(Decision.PADLA_OFF, on.copy(enabled = false).decideFor(stranger, weekend))
    }

    @Test
    fun `nothing is rejected while Padla cannot screen calls, as when the access to the phone or the contacts is revoked`() {
        for (readiness in Readiness.entries - Readiness.READY) {
            assertEquals(Decision.PADLA_OFF, decide(on, readiness, work, stranger, Caller(known = false), weekend, digitsMatch).decision)
        }
        assertEquals(Decision.OFF_DUTY, on.decideFor(stranger, weekend))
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

        assertEquals(Verdict(Decision.PERSONAL, Callers.Contact("jana", "Jana")), decide(config, Readiness.READY, work, boss, jana, weekend, digitsMatch))
        assertEquals(Verdict(Decision.PERSONAL, Callers.Contact("jana", "Jana")), decide(config, Readiness.READY, work, stranger, jana, weekend, digitsMatch))
        assertEquals(Verdict(Decision.OFF_DUTY), config.verdictFor(boss, weekend, known = true))
    }

    @Test
    fun `a contact rule whose contact is gone lets the contact's last known numbers ring`() {
        val jana = Callers.Contact("jana", "Jana", listOf(boss))
        val gone = Caller(known = false, gone = setOf("jana"))

        for (kind in listOf(CallerKind.PERSONAL, CallerKind.WORK_OWN_HOURS)) {
            val config = on.copy(rules = listOf(rule(jana, kind, hours = listOf(saturdayMorning))))
            assertEquals(Verdict(if (kind == CallerKind.PERSONAL) Decision.PERSONAL else Decision.OWN_HOURS, jana), decide(config, Readiness.READY, work, boss, gone, weekend, digitsMatch))
            assertEquals(Verdict(Decision.OFF_DUTY), decide(config, Readiness.READY, work, stranger, gone, weekend, digitsMatch))
        }
        val working = on.copy(rules = listOf(rule(jana, CallerKind.WORK)))
        assertEquals(Verdict(Decision.WORK, jana), decide(working, Readiness.READY, mixed, boss, gone, duringWork, digitsMatch))
    }

    @Test
    fun `a contact rule whose contact is gone never rejects a call by its last known numbers, which may be someone else's now`() {
        val jana = Callers.Contact("jana", "Jana", listOf(boss))
        val gone = Caller(known = false, gone = setOf("jana"))

        val blocked = on.copy(rules = listOf(rule(jana, CallerKind.BLOCKED)))
        assertEquals(Verdict(Decision.WORK), decide(blocked, Readiness.READY, work, boss, gone, duringWork, digitsMatch))
        val working = on.copy(rules = listOf(rule(jana, CallerKind.WORK), rule(Callers.Unknown, CallerKind.PERSONAL)))
        assertEquals(Verdict(Decision.PERSONAL, Callers.Unknown), decide(working, Readiness.READY, mixed, boss, gone, weekend, digitsMatch))
        val ownHours = on.copy(rules = listOf(rule(jana, CallerKind.WORK_OWN_HOURS, hours = listOf(saturdayMorning))))
        assertEquals(Verdict(Decision.PERSONAL), decide(ownHours, Readiness.READY, mixed, boss, gone, at(SATURDAY, "13:00"), digitsMatch))
    }

    @Test
    fun `a contact rule whose contact is still there matches it alone, not its last known numbers`() {
        val config = on.copy(rules = listOf(rule(Callers.Contact("jana", "Jana", listOf(boss)), CallerKind.PERSONAL)))

        assertEquals(Verdict(Decision.OFF_DUTY), config.verdictFor(boss, weekend))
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

        assertEquals(Verdict(Decision.PERSONAL, Callers.Unknown), decide(config, Readiness.READY, work, "", Caller(known = false), weekend) { _, _ -> true })
        assertEquals(Verdict(Decision.PERSONAL, Callers.Unknown), decide(config, Readiness.READY, work, "", Caller(known = true, labels = setOf("Clients")), weekend) { _, _ -> true })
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
        val config = on.copy(rules = listOf(rule(Callers.Number(boss), CallerKind.WORK_OWN_HOURS, listOf(saturdayMorning))))

        assertEquals(Verdict(Decision.OWN_HOURS, Callers.Number(boss)), config.verdictFor(boss, weekend))
        assertEquals(Verdict(Decision.OUTSIDE_OWN_HOURS, Callers.Number(boss)), config.verdictFor(boss, duringWork))
        assertTrue(Decision.OUTSIDE_OWN_HOURS.reject)
        assertEquals(Decision.OUTSIDE_OWN_HOURS, config.toggleAt(evening).decideFor(boss, evening))
        assertEquals(Decision.OWN_HOURS, on.copy(hours = hours(saturdayMorning), rules = config.rules).toggleAt(weekend).decideFor(boss, weekend))
    }

    @Test
    fun `own hours stay stored while the rule is of another kind`() {
        val config = on.copy(rules = listOf(rule(Callers.Number(boss), CallerKind.WORK, listOf(saturdayMorning))))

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
    fun `the global state follows the plan`() {
        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), on.globalState(duringWork))
        assertEquals(GlobalState(Duty.OFF, until = at(MONDAY, "09:00", week = 1)), on.globalState(weekend))
    }

    @Test
    fun `working days above an exception are work during it, as they make the plan`() {
        val call = HourRule(weekly(FRIDAY, intervals = listOf(interval("09:00", "10:00"))))
        val config = on.copy(hours = listOf(call, vacation) + on.hours)

        assertEquals(GlobalState(Duty.WORK, until = at(FRIDAY, "10:00")), config.globalState(at(FRIDAY, "09:00")))
        assertEquals(GlobalState(Duty.BREAK, until = at(FRIDAY, "17:00")), config.globalState(at(FRIDAY, "10:00")))
        assertEquals(Decision.WORK, config.decideFor(stranger, at(FRIDAY, "09:30")))
    }

    @Test
    fun `where all the rules differ from the plan, the state is a break or overtime`() {
        val config = on.with(
            unavailable(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "13:00")),
            available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "19:00")),
            available(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "11:00")),
            unavailable(at(WEDNESDAY, "20:00"), at(WEDNESDAY, "21:00")),
        )

        assertEquals(Duty.BREAK, config.globalState(at(WEDNESDAY, "12:30")).duty)
        assertEquals(Duty.OVERTIME, config.globalState(at(WEDNESDAY, "18:30")).duty)
        assertEquals(Duty.WORK, config.globalState(at(WEDNESDAY, "10:30")).duty)
        assertEquals(Duty.OFF, config.globalState(at(WEDNESDAY, "20:30")).duty)
    }

    @Test
    fun `a Once rule changes the state across an overnight interval`() {
        val night = on.copy(hours = listOf(unavailable(at(SUNDAY, "00:00"), at(SUNDAY, "01:00"))) + hours(weekly(SATURDAY, intervals = listOf(interval("22:00", "02:00")))))

        assertEquals(GlobalState(Duty.WORK, until = at(SUNDAY, "00:00")), night.globalState(at(SATURDAY, "23:00")))
        assertEquals(GlobalState(Duty.BREAK, until = at(SUNDAY, "01:00")), night.globalState(at(SUNDAY, "00:00")))
        assertEquals(GlobalState(Duty.WORK, until = at(SUNDAY, "02:00")), night.globalState(at(SUNDAY, "01:00")))
        assertEquals(GlobalState(Duty.OFF, until = at(SATURDAY, "22:00", week = 1)), night.globalState(at(SUNDAY, "02:00")))
    }

    @Test
    fun `a vacation over time off leaves it clocked out, and the work after it ends a break`() {
        val config = on.with(unavailable(at(SATURDAY, "00:00"), at(MONDAY, "12:00", week = 1)))

        assertEquals(GlobalState(Duty.OFF, until = at(MONDAY, "09:00", week = 1)), config.globalState(weekend))
        assertEquals(GlobalState(Duty.BREAK, until = at(MONDAY, "12:00", week = 1)), config.globalState(at(MONDAY, "09:00", week = 1)))
        assertEquals(at(MONDAY, "12:00", week = 1), config.fateChange(weekend))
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
        val split = on.copy(hours = hours(weekly(WEDNESDAY, intervals = listOf(interval("08:00", "12:00"), interval("12:30", "16:30")))))

        assertEquals(at(WEDNESDAY, "12:00"), split.fateChange(duringWork))
        assertEquals(at(WEDNESDAY, "12:30"), split.fateChange(at(WEDNESDAY, "12:10")))
    }

    @Test
    fun `the fate of work calls follows working hours over midnight`() {
        val night = on.copy(hours = hours(weekly(SATURDAY, intervals = listOf(interval("22:00", "02:00")))))

        assertEquals(at(SUNDAY, "02:00"), night.fateChange(at(SATURDAY, "23:00")))
        assertEquals(at(SUNDAY, "02:00"), night.toggleAt(at(SATURDAY, "20:00")).fateChange(at(SATURDAY, "20:00")))
    }

    @Test
    fun `work calls that always ring, or while Padla is off, never change their fate`() {
        val always = on.copy(hours = hours(weekly(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00")))))

        assertNull(always.fateChange(duringWork))
        assertNull(on.copy(enabled = false).fateChange(duringWork))
    }

    @Test
    fun `toggling again cancels it`() {
        val cancelled = on.toggleAt(evening).toggleAt(at(WEDNESDAY, "21:00"))

        assertEquals(on.globalState(at(WEDNESDAY, "21:00")), cancelled.globalState(at(WEDNESDAY, "21:00")))
    }

    @Test
    fun `an ended Once rule is ignored`() {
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
    fun `without working days work calls are always rejected, and a toggle allows them until switched back`() {
        val none = on.copy(hours = emptyList())

        assertEquals(GlobalState(Duty.OFF, until = null), none.globalState(duringWork))
        assertNull(none.fateChange(duringWork))
        val allowed = none.toggleAt(duringWork)
        assertEquals(listOf(available(duringWork, null, id = 2)), allowed.hours)
        assertEquals(GlobalState(Duty.OVERTIME, until = null), allowed.globalState(at(SATURDAY, "10:00", week = 3)))
        assertTrue(allowed.untilSwitchedBack(duringWork))
        assertFalse(none.untilSwitchedBack(duringWork))
        assertEquals(none.copy(nextId = 3), allowed.toggleAt(at(FRIDAY, "10:00", week = 2)))
    }

    @Test
    fun `working hours that never change are stopped until switched back`() {
        val always = on.copy(hours = hours(weekly(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00")))))

        val stopped = always.toggleAt(duringWork)
        assertEquals(unavailable(duringWork, null, id = 2), stopped.hours.first())
        assertEquals(GlobalState(Duty.BREAK, until = null), stopped.globalState(at(MONDAY, "10:00", week = 4)))
        assertEquals(always.hours, stopped.toggleAt(evening).hours)
    }

    @Test
    fun `without a plan change, the toggle switches over a planned exception and switching back restores it`() {
        val always = on.copy(hours = hours(weekly(*DayOfWeek.entries.toTypedArray(), intervals = listOf(interval("00:00", "00:00")))))
        val onVacation = always.with(vacation.copy(id = 2)).copy(nextId = 3)
        val working = onVacation.toggleAt(duringWork)
        assertEquals(listOf(available(duringWork, null, id = 3), vacation.copy(id = 2)) + always.hours, working.hours)
        assertEquals(Duty.WORK, working.globalState(duringWork).duty)
        assertEquals(onVacation.hours, working.toggleAt(at(WEDNESDAY, "11:00")).hours)

        val onCall = on.copy(hours = listOf(available(at(MONDAY, "00:00"), at(MONDAY, "00:00", week = 1), id = 2)), nextId = 3)
        val off = onCall.toggleAt(evening)
        assertEquals(listOf(unavailable(evening, null, id = 3), onCall.hours.single()), off.hours)
        assertEquals(Duty.OFF, off.globalState(evening).duty)
        assertEquals(onCall.hours, off.toggleAt(at(THURSDAY, "10:00")).hours)
    }

    @Test
    fun `an exception without an end decides from its start on and goes on past the working hours`() {
        val config = on.with(available(at(WEDNESDAY, "18:00"), null))

        assertEquals(GlobalState(Duty.OVERTIME, until = at(THURSDAY, "09:00")), config.globalState(evening))
        assertEquals(Duty.WORK, config.globalState(at(THURSDAY, "10:00")).duty)
        assertEquals(Duty.OVERTIME, config.globalState(at(SATURDAY, "10:00", week = 6)).duty)
        assertNull(config.fateChange(evening))
        assertTrue(config.untilSwitchedBack(evening))
        assertEquals(on.hours, config.toggleAt(at(THURSDAY, "20:00")).hours)
    }

    @Test
    fun `an exception without an end is never removed as past`() {
        val open = available(at(MONDAY, "10:00"), null)
        val config = on.with(open, wednesdayEvening)

        assertEquals(on.with(open).hours, config.withoutPast(at(MONDAY, "10:00", week = 30)).hours)
    }

    @Test
    fun `switching Padla on keeps the Once rules`() {
        val planned = on.copy(enabled = false).with(vacation)

        assertEquals(planned.hours, planned.toggleAt(duringWork).hours)
    }

    @Test
    fun `toggling adds a Once rule on top from now until the plan next changes, and toggling back removes it`() {
        val stopped = on.toggleAt(duringWork)

        assertEquals(listOf(unavailable(duringWork, at(WEDNESDAY, "17:00"), id = 2)) + on.hours, stopped.hours)
        assertEquals(on.hours, stopped.toggleAt(at(WEDNESDAY, "11:00")).hours)
    }

    @Test
    fun `toggling adds its Once rule above weekly rules moved to the top`() {
        val config = on.copy(hours = on.hours + vacation)

        val working = config.toggleAt(at(WEDNESDAY, "19:00"))

        assertEquals(available(at(WEDNESDAY, "19:00"), at(THURSDAY, "09:00"), id = 2), working.hours.first())
        assertEquals(Duty.OVERTIME, working.globalState(at(WEDNESDAY, "19:00")).duty)
    }

    @Test
    fun `a Once rule that a toggle makes starts on the minute`() {
        val stopped = on.toggleAt(duringWork.plusSeconds(30))

        assertEquals(duringWork, stopped.hours.first().once?.from)
    }

    @Test
    fun `an unavailable Once rule is a break in working hours and leaves the time outside them clocked out`() {
        val config = on.with(unavailable(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "20:00")))

        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "12:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.BREAK, until = at(WEDNESDAY, "17:00")), config.globalState(at(WEDNESDAY, "12:00")))
        assertEquals(GlobalState(Duty.OFF, until = at(THURSDAY, "09:00")), config.globalState(at(WEDNESDAY, "17:00")))
        assertEquals(Decision.BREAK, config.decideFor(stranger, at(WEDNESDAY, "13:00")))
    }

    @Test
    fun `an available Once rule is overtime outside working hours and leaves them work`() {
        val config = on.with(available(at(WEDNESDAY, "16:00"), at(WEDNESDAY, "21:00")))

        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.OVERTIME, until = at(WEDNESDAY, "21:00")), config.globalState(at(WEDNESDAY, "17:00")))
        assertEquals(GlobalState(Duty.OFF, until = at(THURSDAY, "09:00")), config.globalState(at(WEDNESDAY, "21:00")))
    }

    @Test
    fun `the first Once rule covering a moment decides, and the ones below it go on after it`() {
        val config = on.with(wednesdayEvening, vacation)

        assertEquals(GlobalState(Duty.BREAK, until = at(WEDNESDAY, "17:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.OFF, until = at(WEDNESDAY, "18:00")), config.globalState(at(WEDNESDAY, "17:00")))
        assertEquals(GlobalState(Duty.OVERTIME, until = at(WEDNESDAY, "20:00")), config.globalState(at(WEDNESDAY, "19:00")))
        assertEquals(GlobalState(Duty.OFF, until = at(THURSDAY, "09:00")), config.globalState(at(WEDNESDAY, "20:00")))
        assertEquals(Duty.BREAK, config.globalState(at(THURSDAY, "10:00")).duty)
        assertEquals(Duty.OFF, on.with(vacation, wednesdayEvening).globalState(at(WEDNESDAY, "19:00")).duty)
    }

    @Test
    fun `where Once rules overlap in part, the one above decides the overlap and each its own part`() {
        val late = available(at(WEDNESDAY, "16:00"), at(WEDNESDAY, "19:00"))
        val early = unavailable(at(WEDNESDAY, "15:00"), at(WEDNESDAY, "17:00"))
        val config = on.with(late, early)

        assertEquals(Duty.BREAK, config.globalState(at(WEDNESDAY, "15:30")).duty)
        assertEquals(Duty.WORK, config.globalState(at(WEDNESDAY, "16:30")).duty)
        assertEquals(Duty.OVERTIME, config.globalState(at(WEDNESDAY, "17:30")).duty)
    }

    @Test
    fun `Once rules nest at any depth`() {
        val afternoon = available(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "18:00"))
        val meeting = unavailable(at(WEDNESDAY, "14:00"), at(WEDNESDAY, "15:00"))
        val config = on.with(meeting, afternoon, vacation)

        assertEquals(Duty.BREAK, config.globalState(at(WEDNESDAY, "11:00")).duty)
        assertEquals(Duty.WORK, config.globalState(at(WEDNESDAY, "13:00")).duty)
        assertEquals(Duty.BREAK, config.globalState(at(WEDNESDAY, "14:30")).duty)
        assertEquals(Duty.WORK, config.globalState(at(WEDNESDAY, "15:00")).duty)
        assertEquals(Duty.OVERTIME, config.globalState(at(WEDNESDAY, "17:30")).duty)
        assertEquals(Duty.OFF, config.globalState(at(WEDNESDAY, "18:00")).duty)
    }

    @Test
    fun `a new Once rule goes to the top, and a new weekly rule to the top of the weekly ones below the last Once rule`() {
        val config = on.copy(hours = listOf(vacation.copy(id = 2), on.hours.single(), wednesdayEvening.copy(id = 3)), nextId = 4)
        val call = available(at(WEDNESDAY, "13:00"), at(WEDNESDAY, "14:00"))
        val friday = HourRule(weekly(FRIDAY, intervals = listOf(interval("18:00", "20:00"))))

        val (once, onceAt) = config.withNewHourRule(call)
        val (week, weekAt) = on.with(vacation.copy(id = 2)).copy(nextId = 3).withNewHourRule(friday)

        assertEquals(0, onceAt)
        assertEquals(listOf(call.copy(id = 4)) + config.hours, once.hours)
        assertEquals(5L, once.nextId)
        assertEquals(1, weekAt)
        assertEquals(listOf(vacation.copy(id = 2), friday.copy(id = 3)) + on.hours, week.hours)
        assertEquals(3, config.withNewHourRule(friday).second)
        assertEquals(0, on.withNewHourRule(friday).second)
    }

    @Test
    fun `the state lasts across edges of rules that change nothing`() {
        val config = on.with(available(at(WEDNESDAY, "10:30"), at(WEDNESDAY, "11:00")))

        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), config.globalState(duringWork))
    }

    @Test
    fun `a Once rule decides also without weekly rules`() {
        val config = on.copy(hours = listOf(wednesdayEvening))

        assertEquals(GlobalState(Duty.OFF, until = at(WEDNESDAY, "18:00")), config.globalState(duringWork))
        assertEquals(GlobalState(Duty.OVERTIME, until = at(WEDNESDAY, "20:00")), config.globalState(at(WEDNESDAY, "19:00")))
        assertEquals(GlobalState(Duty.OFF, until = null), config.globalState(at(WEDNESDAY, "20:00")))
    }

    @Test
    fun `work calls stay rejected through a vacation until a Once rule inside it allows them`() {
        val config = on.with(wednesdayEvening, vacation)

        assertEquals(at(WEDNESDAY, "18:00"), config.fateChange(at(TUESDAY, "10:00")))
        assertEquals(at(WEDNESDAY, "20:00"), config.fateChange(at(WEDNESDAY, "19:00")))
        assertEquals(at(MONDAY, "09:00", week = 1), config.fateChange(at(WEDNESDAY, "20:00")))
    }

    @Test
    fun `work calls ring until a planned Once rule stops them`() {
        val config = on.with(unavailable(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "13:00")))

        assertEquals(at(WEDNESDAY, "12:00"), config.fateChange(duringWork))
        assertEquals(at(WEDNESDAY, "13:00"), config.fateChange(at(WEDNESDAY, "12:30")))
    }

    @Test
    fun `toggling during a longer Once rule flips the state until the plan next changes, and the rule goes on after`() {
        val config = on.with(vacation)

        val working = config.toggleAt(duringWork)
        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), working.globalState(duringWork))
        assertEquals(Duty.BREAK, working.globalState(at(THURSDAY, "10:00")).duty)

        val overtime = config.toggleAt(evening)
        assertEquals(GlobalState(Duty.OVERTIME, until = at(THURSDAY, "09:00")), overtime.globalState(evening))
        assertEquals(Duty.BREAK, overtime.globalState(at(THURSDAY, "09:00")).duty)
    }

    @Test
    fun `toggling ends the deciding Once rules that end before the plan next changes`() {
        val call = available(at(WEDNESDAY, "13:00"), at(WEDNESDAY, "13:30"))
        val config = on.with(call, vacation)

        val stopped = config.toggleAt(at(WEDNESDAY, "13:10"))

        assertEquals(on.with(vacation).hours, stopped.hours)
        assertEquals(Duty.BREAK, stopped.globalState(at(WEDNESDAY, "13:10")).duty)
    }

    @Test
    fun `toggling removes only the Once rules that decide, so a longer one inside the working hours stays`() {
        val morning = unavailable(at(WEDNESDAY, "09:00"), at(WEDNESDAY, "12:00"))
        val call = available(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "10:30"))

        val stopped = on.with(call, morning).toggleAt(at(WEDNESDAY, "10:10"))

        assertEquals(on.with(morning).hours, stopped.hours)
        assertEquals(GlobalState(Duty.BREAK, until = at(WEDNESDAY, "12:00")), stopped.globalState(at(WEDNESDAY, "10:10")))
    }

    @Test
    fun `toggling against a longer Once rule above adds one on top, and the rules below stay`() {
        val call = available(at(WEDNESDAY, "13:00"), at(WEDNESDAY, "13:30"), id = 3)
        val config = on.with(vacation.copy(id = 2), call).copy(nextId = 4)

        val working = config.toggleAt(at(WEDNESDAY, "13:10"))

        assertEquals(listOf(available(at(WEDNESDAY, "13:10"), at(WEDNESDAY, "17:00"), id = 4)) + config.hours, working.hours)
        assertEquals(GlobalState(Duty.WORK, until = at(WEDNESDAY, "17:00")), working.globalState(at(WEDNESDAY, "13:10")))
    }

    @Test
    fun `toggling keeps Once rules planned for later`() {
        val later = unavailable(at(WEDNESDAY, "15:00"), at(WEDNESDAY, "16:00"))
        val stopped = on.with(later).toggleAt(duringWork)

        assertEquals(on.with(unavailable(duringWork, at(WEDNESDAY, "17:00"), id = 2), later).hours, stopped.hours)
        assertEquals(on.with(later).hours, stopped.toggleAt(at(WEDNESDAY, "11:00")).hours)
    }

    @Test
    fun `an exception can end with a toggle even when the plan never changes`() {
        val config = on.copy(hours = listOf(wednesdayEvening))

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
    fun `ended Once rules and caller rules are removed, started caller rules lose their start, and the rest are kept`() {
        val past = unavailable(at(MONDAY, "10:00"), at(MONDAY, "11:00"))
        val current = available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "21:00"))
        val upcoming = unavailable(at(FRIDAY, "12:00"), at(FRIDAY, "13:00"))
        val always = rule(Callers.Unknown, CallerKind.BLOCKED)
        val ended = rule(Callers.Number(boss), CallerKind.PERSONAL).copy(until = at(WEDNESDAY, "20:00"))
        val ending = rule(Callers.Number(stranger), CallerKind.PERSONAL).copy(until = at(WEDNESDAY, "21:00"))
        val pending = rule(Callers.Contacts, CallerKind.PERSONAL).copy(from = at(FRIDAY, "12:00"))
        val started = rule(Callers.Label("Family"), CallerKind.PERSONAL).copy(from = at(WEDNESDAY, "19:00"), until = at(WEDNESDAY, "22:00"))
        val config = on.with(past, current, upcoming).copy(rules = listOf(ended, ending, pending, started, always))

        assertEquals(
            on.with(current, upcoming).copy(rules = listOf(ending, pending, started.copy(from = null), always)),
            config.withoutPast(at(WEDNESDAY, "20:00")),
        )
    }

    private fun check(above: List<Int> = emptyList(), never: Boolean = false, changesNothing: Boolean = false) = HourCheck(above, never, changesNothing)

    @Test
    fun `an exception without an end, being a manual switch, keeps no rule below it from applying or changing anything`() {
        val switchedOff = unavailable(at(MONDAY, "07:00"), null)
        val switchedOn = available(at(MONDAY, "07:00"), null)

        assertEquals(check(), on.copy(hours = listOf(switchedOff) + on.hours).hourChecks(mondayMorning)[1])
        assertEquals(check(), on.copy(hours = listOf(switchedOn, wednesdayEvening) + on.hours).hourChecks(mondayMorning)[1])
        assertEquals(check(changesNothing = true), on.copy(hours = listOf(switchedOn) + on.hours + HourRule(weekly(MONDAY, intervals = listOf(interval("10:00", "11:00"))))).hourChecks(mondayMorning)[2])
    }

    @Test
    fun `rules that overlap nothing above them are not covered`() {
        val config = on.with(wednesdayEvening, unavailable(at(WEDNESDAY, "16:00"), at(WEDNESDAY, "17:00")))

        assertEquals(listOf(check(), check(), check(listOf(1))), config.hourChecks(mondayMorning))
    }

    @Test
    fun `a rule below one that covers all of it never applies`() {
        assertEquals(check(listOf(0), never = true), on.with(vacation, wednesdayEvening).hourChecks(mondayMorning)[1])
        assertEquals(check(listOf(0), never = true), on.copy(hours = on.hours + unavailable(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "11:00"))).hourChecks(mondayMorning)[1])
    }

    @Test
    fun `working days within other working days change nothing, whichever comes first`() {
        val wednesday = HourRule(weekly(WEDNESDAY, intervals = listOf(interval("10:00", "12:00"))))
        val evening = HourRule(weekly(WEDNESDAY, intervals = listOf(interval("10:00", "20:00"))))

        assertEquals(check(changesNothing = true), on.copy(hours = on.hours + wednesday).hourChecks(mondayMorning)[1])
        assertEquals(check(changesNothing = true), on.copy(hours = listOf(wednesday) + on.hours).hourChecks(mondayMorning)[0])
        assertEquals(check(), on.copy(hours = on.hours + evening).hourChecks(mondayMorning)[1])
    }

    @Test
    fun `working days below a long exception still apply after it ends`() {
        val wednesday = HourRule(weekly(WEDNESDAY, intervals = listOf(interval("10:00", "12:00"))))
        val config = on.copy(hours = listOf(unavailable(at(MONDAY, "00:00"), at(FRIDAY, "23:00", week = 2)), wednesday))

        assertEquals(check(listOf(0)), config.hourChecks(mondayMorning)[1])
    }

    @Test
    fun `a rule above a longer one takes only part of it`() {
        val checks = on.with(wednesdayEvening, vacation).hourChecks(mondayMorning)

        assertEquals(check(listOf(0)), checks[1])
        assertEquals(check(listOf(1)), checks[2])
    }

    @Test
    fun `rules above that together span one leave it nothing`() {
        val first = unavailable(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "19:00"))
        val second = available(at(WEDNESDAY, "18:30"), at(WEDNESDAY, "20:00"))
        val gap = available(at(WEDNESDAY, "19:30"), at(WEDNESDAY, "20:00"))

        assertEquals(check(listOf(0, 1), never = true), on.with(first, second, wednesdayEvening).hourChecks(mondayMorning)[2])
        assertEquals(check(listOf(0, 1)), on.with(first, gap, wednesdayEvening).hourChecks(mondayMorning)[2])
    }

    @Test
    fun `a rule in force counts only what is left of it`() {
        val rest = available(at(WEDNESDAY, "19:00"), at(WEDNESDAY, "20:00"))
        val config = on.with(rest, wednesdayEvening)

        assertEquals(check(listOf(0)), config.hourChecks(at(WEDNESDAY, "18:30"))[1])
        assertEquals(check(listOf(0), never = true), config.hourChecks(at(WEDNESDAY, "19:00"))[1])
    }

    @Test
    fun `a rule that only repeats what work calls do anyway changes nothing`() {
        val inHours = available(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "12:00"))
        val outside = unavailable(at(WEDNESDAY, "18:00"), at(THURSDAY, "08:00"))
        val acrossTheEnd = unavailable(at(WEDNESDAY, "16:00"), at(WEDNESDAY, "18:00"))

        assertEquals(
            listOf(check(changesNothing = true), check(changesNothing = true), check()),
            on.with(inHours, outside, acrossTheEnd).hourChecks(mondayMorning).take(3),
        )
    }

    @Test
    fun `whether a rule changes anything counts the rules below it and only its part that those above leave`() {
        val inHours = available(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "12:00"))
        assertEquals(check(), on.with(inHours, vacation).hourChecks(mondayMorning)[0])

        val rest = unavailable(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "17:00"))
        val late = unavailable(at(WEDNESDAY, "16:00"), at(WEDNESDAY, "18:00"))
        assertEquals(check(listOf(0), changesNothing = true), on.with(rest, late).hourChecks(mondayMorning)[1])
    }

    @Test
    fun `an exception notes the exceptions below it that it overlaps, and whether it lies inside one, and working days note none`() {
        val config = on.with(wednesdayEvening, unavailable(at(WEDNESDAY, "19:00"), at(WEDNESDAY, "21:00")), vacation)
        val friday = on.copy(hours = hours(weekly(FRIDAY, intervals = listOf(interval("10:00", "12:00")))) + on.hours)

        assertEquals(listOf(Overlap(1, inside = false), Overlap(2, inside = true)), config.overlapsBelow(0, mondayMorning))
        assertEquals(listOf(Overlap(1, inside = true)), on.with(unavailable(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "11:00")), vacation).overlapsBelow(0, mondayMorning))
        assertEquals(emptyList<Overlap>(), friday.overlapsBelow(0, mondayMorning))
        assertEquals(emptyList<Overlap>(), on.with(wednesdayEvening).overlapsBelow(0, mondayMorning))
    }

    @Test
    fun `a day's plan shows its working time with the Once rules that change it`() {
        val config = on.with(
            unavailable(at(WEDNESDAY, "12:00"), at(WEDNESDAY, "14:00")),
            available(at(WEDNESDAY, "18:00"), at(WEDNESDAY, "20:00")),
            available(at(WEDNESDAY, "10:00"), at(WEDNESDAY, "11:00")),
        )

        assertEquals(
            listOf(Stretch(540, 720, Duty.WORK), Stretch(720, 840, Duty.BREAK), Stretch(840, 1020, Duty.WORK), Stretch(1080, 1200, Duty.OVERTIME)),
            config.dayPlan(at(WEDNESDAY, "00:00").toLocalDate()),
        )
    }

    @Test
    fun `a vacation hatches the whole working time of its days, also while Padla is off, and a free day stays empty`() {
        val config = on.copy(enabled = false).with(vacation)

        assertEquals(listOf(Stretch(540, 1020, Duty.BREAK)), config.dayPlan(at(TUESDAY, "00:00").toLocalDate()))
        assertEquals(emptyList<Stretch>(), config.dayPlan(at(SATURDAY, "00:00").toLocalDate()))
    }

    @Test
    fun `a day's plan hatches an exception without an end from its start through every later day`() {
        val none = on.copy(hours = listOf(available(at(WEDNESDAY, "10:00"), null)))
        val week = on.with(available(at(WEDNESDAY, "10:00"), null))

        assertEquals(listOf(Stretch(600, MINUTES_PER_DAY, Duty.OVERTIME)), none.dayPlan(at(WEDNESDAY, "00:00").toLocalDate()))
        assertEquals(listOf(Stretch(0, MINUTES_PER_DAY, Duty.OVERTIME)), none.dayPlan(at(THURSDAY, "00:00").toLocalDate()))
        assertEquals(listOf(Stretch(0, MINUTES_PER_DAY, Duty.OVERTIME)), none.dayPlan(at(TUESDAY, "00:00", week = 1).toLocalDate()))
        assertEquals(
            listOf(Stretch(0, 540, Duty.OVERTIME), Stretch(540, 1020, Duty.WORK), Stretch(1020, MINUTES_PER_DAY, Duty.OVERTIME)),
            week.dayPlan(at(THURSDAY, "00:00").toLocalDate()),
        )
    }

    @Test
    fun `the week chart shows each moment's next occurrence, so today's row before now is the same weekday next week`() {
        val now = at(WEDNESDAY, "10:00")
        val today = now.toLocalDate()
        val switched = on.copy(hours = listOf(available(now, null)))
        val nextWeek = on.with(unavailable(at(WEDNESDAY, "00:00", week = 1), at(SATURDAY, "00:00", week = 1)))
        val morning = on.with(unavailable(at(WEDNESDAY, "08:00"), at(WEDNESDAY, "12:00")))

        assertEquals(listOf(Stretch(0, MINUTES_PER_DAY, Duty.OVERTIME)), switched.comingPlan(today, now))
        assertEquals(listOf(Stretch(0, MINUTES_PER_DAY, Duty.OVERTIME)), switched.comingPlan(today.plusDays(3), now))
        assertEquals(listOf(Stretch(540, 600, Duty.BREAK), Stretch(600, 1020, Duty.WORK)), nextWeek.comingPlan(today, now))
        assertEquals(listOf(Stretch(540, 600, Duty.WORK), Stretch(600, 720, Duty.BREAK), Stretch(720, 1020, Duty.WORK)), morning.comingPlan(today, now))
        assertEquals(on.dayPlan(today.plusDays(1)), morning.comingPlan(today.plusDays(1), now))
    }

    @Test
    fun `a day's plan follows working time over midnight`() {
        val night = on.copy(hours = hours(weekly(TUESDAY, intervals = listOf(interval("22:00", "02:00")))))

        assertEquals(listOf(Stretch(1320, MINUTES_PER_DAY, Duty.WORK)), night.dayPlan(at(TUESDAY, "00:00").toLocalDate()))
        assertEquals(listOf(Stretch(0, 120, Duty.WORK)), night.dayPlan(at(WEDNESDAY, "00:00").toLocalDate()))
    }
}
