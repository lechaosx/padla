package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek.MONDAY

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

        assertEquals(emptyList<Problem>(), config.problems(Readiness.READY, emptyList(), gone = emptySet(), labels = listOf("Colleagues")))
    }

    @Test
    fun `SIM cards without a role are one problem`() {
        val other = Sim(3, slot = 0, carrier = "Vodafone CZ", number = null)

        assertEquals(listOf(Problem.NewSims(listOf(other, newSim))), on.problems(Readiness.READY, listOf(other, newSim), emptySet(), emptyList()))
    }

    @Test
    fun `rules that let calls ring and lost their contact or label are one problem`() {
        val config = on.with(
            CallerRule(jana, CallerKind.PERSONAL),
            CallerRule(colleagues, CallerKind.WORK),
            CallerRule(petr, CallerKind.WORK_OWN_HOURS),
            CallerRule(jana, CallerKind.WORK, until = at(MONDAY, "09:00")),
        )

        assertEquals(
            listOf(Problem.LostCallers(listOf(jana, colleagues, petr))),
            config.problems(Readiness.READY, emptyList(), gone = setOf("jana", "petr"), labels = listOf("Family")),
        )
    }

    @Test
    fun `a gone contact whose numbers are known still rings, so it needs no attention`() {
        val config = on.with(CallerRule(jana.copy(numbers = listOf("+420777000111")), CallerKind.PERSONAL))

        assertEquals(emptyList<Problem>(), config.problems(Readiness.READY, emptyList(), gone = setOf("jana"), labels = emptyList()))
    }

    @Test
    fun `a blocked caller that is gone lets calls ring, which needs no attention`() {
        val config = on.with(CallerRule(jana, CallerKind.BLOCKED), CallerRule(colleagues, CallerKind.BLOCKED))

        assertEquals(emptyList<Problem>(), config.problems(Readiness.READY, emptyList(), gone = setOf("jana"), labels = emptyList()))
    }

    @Test
    fun `contacts that cannot be read tell of no lost callers`() {
        val config = on.with(CallerRule(jana, CallerKind.PERSONAL), CallerRule(colleagues, CallerKind.PERSONAL))

        assertEquals(emptyList<Problem>(), config.problems(Readiness.READY, emptyList(), gone = null, labels = null))
    }

    @Test
    fun `nothing needs attention while Padla is switched off`() {
        val config = on.copy(enabled = false).with(CallerRule(jana, CallerKind.PERSONAL))

        assertEquals(emptyList<Problem>(), config.problems(Readiness.READY, listOf(newSim), gone = setOf("jana"), labels = emptyList()))
    }

    @Test
    fun `nothing needs attention while Padla cannot screen calls, as Inactive says what it lacks`() {
        val config = on.with(CallerRule(jana, CallerKind.PERSONAL))

        for (readiness in Readiness.entries - Readiness.READY) {
            assertEquals(readiness.name, emptyList<Problem>(), config.problems(readiness, listOf(newSim), gone = setOf("jana"), labels = emptyList()))
        }
    }

    @Test
    fun `each problem is named once, whatever else needs attention`() {
        val config = on.with(CallerRule(jana, CallerKind.PERSONAL))

        assertEquals(
            listOf(Problem.NewSims(listOf(newSim)), Problem.LostCallers(listOf(jana))),
            config.problems(Readiness.READY, listOf(newSim), gone = setOf("jana"), labels = emptyList()),
        )
    }
}
