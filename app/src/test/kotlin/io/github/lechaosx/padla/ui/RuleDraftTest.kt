package io.github.lechaosx.padla.ui

import androidx.compose.runtime.saveable.SaverScope
import io.github.lechaosx.padla.Block
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.SATURDAY
import java.time.LocalTime

class RuleDraftTest {
    private val boss = CallerRule(Callers.Number("+420 777 000 111"), CallerKind.PERSONAL)
    private val jana = CallerRule(Callers.Contact("jana", "Jana"), CallerKind.PERSONAL)
    private val clients = CallerRule(Callers.Label("Clients"), CallerKind.WORK)
    private val unknown = CallerRule(Callers.Unknown, CallerKind.BLOCKED)
    private val config = Config(rules = listOf(boss, jana, clients, unknown))
    private val saturday = Schedule(listOf(Block(setOf(SATURDAY), listOf(Interval(LocalTime.of(10, 0), LocalTime.of(12, 0))))))

    @Test
    fun `saving a draft replaces its rule in place, or adds a new rule where its callers go`() {
        val edited = clients.copy(kind = CallerKind.WORK_OWN_HOURS, hours = saturday)
        assertEquals(config.copy(rules = listOf(boss, jana, edited, unknown)) to 2, config.withDraft(RuleDraft(2, clients, edited)))

        val petr = CallerRule(Callers.Contact("petr", "Petr"), CallerKind.WORK)
        assertEquals(config.copy(rules = listOf(boss, petr, jana, clients, unknown)) to 1, config.withDraft(RuleDraft(null, petr, petr)))
    }

    @Test
    fun `a new rule for one number of a contact goes first, and an edited rule keeps its place whatever it applies to`() {
        val janaWork = CallerRule(Callers.Number("+420 233 000 444"), CallerKind.WORK)
        val petr = CallerRule(Callers.Contact("petr", "Petr"), CallerKind.WORK)

        assertEquals(0, config.withDraft(RuleDraft(null, petr, janaWork)).second)
        assertEquals(1, config.withDraft(RuleDraft(null, janaWork, petr)).second)
        assertEquals(config.copy(rules = listOf(boss, janaWork, clients, unknown)) to 1, config.withDraft(RuleDraft(1, jana, janaWork)))
    }

    @Test
    fun `undoing a deletion puts the rule back before the rule that followed it`() {
        val (without, deleted) = config.withoutRule(1)
        val restored = { rules: List<CallerRule> -> Config(rules = rules).withRestoredRule(deleted!!).rules }

        assertEquals(listOf(boss, clients, unknown), without.rules)
        assertEquals(config, without.withRestoredRule(deleted!!))
        val other = CallerRule(Callers.Number("+420 608 000 222"), CallerKind.WORK)
        assertEquals(listOf(other, boss, jana, clients, unknown), restored(listOf(other, boss, clients, unknown)))
        assertEquals(listOf(boss, jana, unknown), restored(listOf(boss, unknown)))
        assertEquals(listOf(unknown, jana), restored(listOf(unknown)))
    }

    @Test
    fun `undoing the deletion of the last rule puts it back after the rule before it`() {
        val (_, deleted) = config.withoutRule(3)

        assertEquals(config, config.withoutRule(3).first.withRestoredRule(deleted!!))
        assertEquals(listOf(clients, unknown, boss), Config(rules = listOf(clients, boss)).withRestoredRule(deleted).rules)
    }

    @Test
    fun `closing loses an edit only once the own hours differ from those it started with`() {
        val ownHours = clients.copy(kind = CallerKind.WORK_OWN_HOURS)

        assertFalse(RuleDraft(2, clients, clients.copy(callers = Callers.Label("Family"), kind = CallerKind.PERSONAL)).losesHours)
        assertFalse(RuleDraft(null, jana, jana.copy(callers = Callers.Number("+420 233 000 444"), kind = CallerKind.WORK_OWN_HOURS)).losesHours)
        assertTrue(RuleDraft(2, clients, ownHours.copy(hours = saturday)).losesHours)
        assertTrue(RuleDraft(null, jana, ownHours.copy(hours = saturday)).losesHours)
        // Edited hours are lost also while another kind is chosen, as the rule keeps them.
        assertTrue(RuleDraft(2, ownHours, ownHours.copy(kind = CallerKind.PERSONAL, hours = saturday)).losesHours)
    }

    @Test
    fun `a saved draft restores with its own hours`() {
        val draft = RuleDraft(2, clients, clients.copy(kind = CallerKind.WORK_OWN_HOURS, hours = saturday))
        val saved = with(DraftSaver) { SaverScope { true }.save(draft) }

        assertEquals(draft, DraftSaver.restore(saved!!))
    }
}
