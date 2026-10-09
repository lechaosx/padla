package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.Duration
import java.time.Instant

class AttentionTest {
    private val newSim = Sim(2, slot = 1, carrier = "O2 CZ", number = null)
    private val jana = Callers.Contact("jana", "Jana")
    private val petr = Callers.Contact("petr", "Petr")
    private val colleagues = Callers.Label("Colleagues")
    private val on = Config(enabled = true)

    private fun Config.with(vararg rules: CallerRule) = copy(rules = rules.toList())

    @Test
    fun `nothing needs attention while the setup holds`() {
        val config = on.with(CallerRule(jana, CallerKind.PERSONAL), CallerRule(colleagues, CallerKind.WORK))

        assertEquals(emptyList<Cause>(), config.causes(Readiness.READY, emptyList(), gone = emptySet(), labels = listOf("Colleagues"), unscreened = emptyList()))
    }

    @Test
    fun `SIM cards without a role are one cause`() {
        val other = Sim(3, slot = 0, carrier = "Vodafone CZ", number = null)

        assertEquals(listOf(Cause.NewSims(listOf(other, newSim))), on.causes(Readiness.READY, listOf(other, newSim), emptySet(), emptyList(), emptyList()))
    }

    @Test
    fun `rules that let calls ring and lost their contact or label are one cause`() {
        val config = on.with(
            CallerRule(jana, CallerKind.PERSONAL),
            CallerRule(colleagues, CallerKind.WORK),
            CallerRule(petr, CallerKind.WORK_OWN_HOURS),
            CallerRule(jana, CallerKind.WORK, until = at(MONDAY, "09:00")),
        )

        assertEquals(
            listOf(Cause.LostCallers(listOf(jana, colleagues, petr))),
            config.causes(Readiness.READY, emptyList(), gone = setOf("jana", "petr"), labels = listOf("Family"), unscreened = emptyList()),
        )
    }

    @Test
    fun `a gone contact whose numbers are known still rings, so it needs no attention`() {
        val config = on.with(CallerRule(jana.copy(numbers = listOf("+420777000111")), CallerKind.PERSONAL))

        assertEquals(emptyList<Cause>(), config.causes(Readiness.READY, emptyList(), gone = setOf("jana"), labels = emptyList(), unscreened = emptyList()))
    }

    @Test
    fun `a blocked caller that is gone lets calls ring, which needs no attention`() {
        val config = on.with(CallerRule(jana, CallerKind.BLOCKED), CallerRule(colleagues, CallerKind.BLOCKED))

        assertEquals(emptyList<Cause>(), config.causes(Readiness.READY, emptyList(), gone = setOf("jana"), labels = emptyList(), unscreened = emptyList()))
    }

    @Test
    fun `contacts that cannot be read tell of no lost callers`() {
        val config = on.with(CallerRule(jana, CallerKind.PERSONAL), CallerRule(colleagues, CallerKind.PERSONAL))

        assertEquals(emptyList<Cause>(), config.causes(Readiness.READY, emptyList(), gone = null, labels = null, unscreened = emptyList()))
    }

    @Test
    fun `nothing needs attention while Padla is switched off`() {
        val config = on.copy(enabled = false).with(CallerRule(jana, CallerKind.PERSONAL))

        assertEquals(emptyList<Cause>(), config.causes(Readiness.READY, listOf(newSim), gone = setOf("jana"), labels = emptyList(), unscreened = listOf(100)))
    }

    @Test
    fun `a SIM card without a role needs no attention while Padla lacks a Work SIM, as Inactive asks for its role`() {
        val config = on.with(CallerRule(jana, CallerKind.PERSONAL))

        assertEquals(
            listOf(Cause.LostCallers(listOf(jana)), Cause.Unscreened(listOf(100))),
            config.causes(Readiness.NO_WORK_SIM, listOf(newSim), gone = setOf("jana"), labels = emptyList(), unscreened = listOf(100)),
        )
    }

    @Test
    fun `calls that rang because Padla could not screen them are one cause`() {
        assertEquals(listOf(Cause.Unscreened(listOf(100, 200))), on.causes(Readiness.READY, emptyList(), emptySet(), emptyList(), unscreened = listOf(100, 200)))
    }

    @Test
    fun `calls Padla could not screen are kept as long as the journal keeps calls`() {
        val now = Instant.parse("2026-10-09T12:00:00Z")
        val old = now.minus(Duration.ofDays(31)).toEpochMilli()
        val recent = now.minus(Duration.ofDays(29)).toEpochMilli()

        assertEquals(listOf(recent), Observed(unscreened = listOf(old, recent)).keptUnscreened(now).unscreened)
    }

    @Test
    fun `each cause is named once, whatever else needs attention`() {
        val config = on.with(CallerRule(jana, CallerKind.PERSONAL))

        assertEquals(
            listOf(Cause.NewSims(listOf(newSim)), Cause.LostCallers(listOf(jana)), Cause.Unscreened(listOf(100))),
            config.causes(Readiness.READY, listOf(newSim), gone = setOf("jana"), labels = emptyList(), unscreened = listOf(100)),
        )
    }
}
