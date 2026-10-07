package io.github.lechaosx.padla.ui

import androidx.compose.runtime.saveable.SaverScope
import io.github.lechaosx.padla.Block
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.Schedule
import io.github.lechaosx.padla.movedBefore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.SATURDAY
import java.time.LocalDateTime
import java.time.LocalTime

class RuleDraftTest {
    private val boss = CallerRule(Callers.Number("+420 777 000 111"), CallerKind.PERSONAL, id = 1)
    private val jana = CallerRule(Callers.Contact("jana", "Jana"), CallerKind.PERSONAL, id = 2)
    private val clients = CallerRule(Callers.Label("Clients"), CallerKind.WORK, id = 3)
    private val unknown = CallerRule(Callers.Unknown, CallerKind.BLOCKED, id = 4)
    private val config = Config(rules = listOf(boss, jana, clients, unknown), nextId = 5)
    private val saturday = Schedule(listOf(Block(setOf(SATURDAY), listOf(Interval(LocalTime.of(10, 0), LocalTime.of(12, 0))))))
    private val tonight = LocalDateTime.of(2026, 10, 6, 21, 0)

    private fun edit(rule: CallerRule, edited: CallerRule = rule) = RuleDraft(rule, edited)

    private fun new(rule: CallerRule) = RuleDraft(rule, rule)

    @Test
    fun `saving a draft replaces its rule in place, or adds a new rule with a new id where its callers go`() {
        val edited = clients.copy(kind = CallerKind.WORK_OWN_HOURS, hours = saturday)
        assertEquals(config.copy(rules = listOf(boss, jana, edited, unknown)) to 2, config.withDraft(edit(clients, edited)))

        val petr = CallerRule(Callers.Contact("petr", "Petr"), CallerKind.WORK)
        assertEquals(config.copy(rules = listOf(boss, petr.copy(id = 5), jana, clients, unknown), nextId = 6) to 1, config.withDraft(new(petr)))
    }

    @Test
    fun `a new rule for one number of a contact goes first, and an edited rule keeps its place whatever it applies to`() {
        val janaWork = CallerRule(Callers.Number("+420 233 000 444"), CallerKind.WORK)
        val petr = CallerRule(Callers.Contact("petr", "Petr"), CallerKind.WORK)

        assertEquals(0, config.withDraft(RuleDraft(petr, janaWork)).second)
        assertEquals(1, config.withDraft(RuleDraft(janaWork, petr)).second)
        val janaNumber = jana.copy(callers = janaWork.callers, kind = CallerKind.WORK)
        assertEquals(config.copy(rules = listOf(boss, janaNumber, clients, unknown)) to 1, config.withDraft(edit(jana, janaNumber)))
    }

    @Test
    fun `saving a rule that was removed meanwhile, as its span ended, adds it again`() {
        val pruned = config.copy(rules = listOf(jana, clients, unknown))
        val edited = boss.copy(until = tonight)

        assertEquals(pruned.copy(rules = listOf(edited, jana, clients, unknown)) to 0, pruned.withDraft(edit(boss, edited)))
    }

    @Test
    fun `saving a draft changes its own rule, also once an earlier rule was removed`() {
        val pruned = config.copy(rules = listOf(jana, clients, unknown))
        val edited = clients.copy(kind = CallerKind.BLOCKED)

        assertEquals(pruned.copy(rules = listOf(jana, edited, unknown)) to 1, pruned.withDraft(edit(clients, edited)))
    }

    @Test
    fun `undoing a deletion puts the rule back before the rule that followed it`() {
        val (without, deleted) = config.withoutRule(jana.id)
        val restored = { rules: List<CallerRule> -> Config(rules = rules).withRestoredRule(deleted!!).rules }

        assertEquals(listOf(boss, clients, unknown), without.rules)
        assertEquals(config, without.withRestoredRule(deleted!!))
        val other = CallerRule(Callers.Number("+420 608 000 222"), CallerKind.WORK, id = 9)
        assertEquals(listOf(other, boss, jana, clients, unknown), restored(listOf(other, boss, clients, unknown)))
        assertEquals(listOf(boss, jana, unknown), restored(listOf(boss, unknown)))
        assertEquals(listOf(unknown, jana), restored(listOf(unknown)))
    }

    @Test
    fun `undoing the deletion of the last rule puts it back after the rule before it`() {
        val (without, deleted) = config.withoutRule(unknown.id)

        assertEquals(config, without.withRestoredRule(deleted!!))
        assertEquals(listOf(clients, unknown, boss), Config(rules = listOf(clients, boss)).withRestoredRule(deleted).rules)
    }

    @Test
    fun `a rule is deleted by its id, also once an earlier rule was removed`() {
        val pruned = config.copy(rules = listOf(jana, clients, unknown))

        assertEquals(listOf(jana, unknown), pruned.withoutRule(clients.id).first.rules)
        assertEquals(pruned to null, pruned.withoutRule(boss.id))
    }

    @Test
    fun `a rule moves by its id before another`() {
        val pruned = config.copy(rules = listOf(jana, clients, unknown))

        assertEquals(listOf(unknown, jana, clients), pruned.rules.movedBefore(unknown.id, jana.id))
        assertEquals(listOf(clients, unknown, jana), pruned.rules.movedBefore(jana.id, null))
    }

    @Test
    fun `closing loses an edit only once the own hours differ from those it started with`() {
        val ownHours = clients.copy(kind = CallerKind.WORK_OWN_HOURS)

        assertFalse(edit(clients, clients.copy(callers = Callers.Label("Family"), kind = CallerKind.PERSONAL)).losesTimes)
        assertFalse(new(jana.copy(id = 0)).copy(rule = jana.copy(id = 0, callers = Callers.Number("+420 233 000 444"), kind = CallerKind.WORK_OWN_HOURS)).losesTimes)
        assertTrue(edit(clients, ownHours.copy(hours = saturday)).losesTimes)
        assertTrue(new(jana.copy(id = 0)).copy(rule = ownHours.copy(id = 0, hours = saturday)).losesTimes)
        // Edited hours are lost also while another kind is chosen, as the rule keeps them.
        assertTrue(edit(ownHours, ownHours.copy(kind = CallerKind.PERSONAL, hours = saturday)).losesTimes)
    }

    @Test
    fun `closing loses an edit also once the span differs from the one it started with`() {
        val withSpan = jana.copy(until = tonight)

        assertTrue(edit(jana, withSpan).losesTimes)
        assertTrue(edit(withSpan, jana).losesTimes)
        assertTrue(edit(withSpan, withSpan.copy(from = tonight.minusHours(3))).losesTimes)
        assertFalse(edit(withSpan, withSpan.copy(kind = CallerKind.WORK)).losesTimes)
    }

    @Test
    fun `a saved draft restores with its own hours and span`() {
        val draft = edit(clients, clients.copy(kind = CallerKind.WORK_OWN_HOURS, hours = saturday, until = tonight))
        val saved = with(DraftSaver) { SaverScope { true }.save(draft) }

        assertEquals(draft, DraftSaver.restore(saved!!))
    }
}
