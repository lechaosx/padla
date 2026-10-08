package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupTest {
    private val sim = Sim(1, slot = 0, carrier = "T-Mobile CZ", number = null)
    private val other = Sim(2, slot = 1, carrier = "O2 CZ", number = null)
    private val ready = Setup(screening = true, access = true, sims = listOf(sim))
    private val work = listOf(SimCard(1, SimRole.WORK))

    @Test
    fun `a present work or mixed SIM makes Padla ready without notifications or phone numbers`() {
        assertEquals(Readiness.READY, ready.readiness(work))
        assertEquals(Readiness.READY, ready.readiness(listOf(SimCard(1, SimRole.MIXED))))
    }

    @Test
    fun `the first thing missing comes first - call screening, then the phone and contacts, then a work SIM`() {
        val nothing = Setup(screening = false, access = false, sims = emptyList())

        assertEquals(Readiness.SCREENING, nothing.readiness(emptyList()))
        assertEquals(Readiness.ACCESS, nothing.copy(screening = true).readiness(emptyList()))
        assertEquals(Readiness.NO_SIM, nothing.copy(screening = true, access = true).readiness(emptyList()))
        assertEquals(Readiness.NO_WORK_SIM, ready.readiness(emptyList()))
        assertEquals(Readiness.SCREENING, ready.copy(screening = false, access = false).readiness(work))
    }

    @Test
    fun `personal, new, and absent SIMs leave nothing to screen`() {
        assertEquals(Readiness.NO_WORK_SIM, ready.readiness(listOf(SimCard(1, SimRole.PERSONAL))))
        assertEquals(Readiness.NO_WORK_SIM, ready.readiness(emptyList()))
        assertEquals(Readiness.NO_WORK_SIM, ready.readiness(listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.WORK))))
    }

    @Test
    fun `first setup counts its three steps until Padla could screen calls once`() {
        assertEquals(1, setupStep(Readiness.SCREENING, setUp = false))
        assertEquals(2, setupStep(Readiness.ACCESS, setUp = false))
        assertEquals(3, setupStep(Readiness.NO_SIM, setUp = false))
        assertEquals(3, setupStep(Readiness.NO_WORK_SIM, setUp = false))
        assertEquals(null, setupStep(Readiness.READY, setUp = false))
        for (readiness in Readiness.entries) assertEquals(null, setupStep(readiness, setUp = true))
    }

    @Test
    fun `while Padla cannot screen calls the reason names only what it lacks, whether it is switched on or not`() {
        fun reason(enabled: Boolean, setup: Setup, stored: List<SimCard>) = inactiveReason(enabled, setup.readiness(stored), simCards(stored, setup.sims))

        for (enabled in listOf(true, false)) {
            assertEquals(R.string.inactive_screening, reason(enabled, ready.copy(screening = false), work))
            assertEquals(R.string.inactive_access, reason(enabled, ready.copy(access = false, sims = emptyList()), work))
            assertEquals(R.string.inactive_no_sim, reason(enabled, ready.copy(sims = emptyList()), work))
            assertEquals(R.string.no_work_sim_new, reason(enabled, ready, emptyList()))
            assertEquals(R.string.no_work_sim_personal_one, reason(enabled, ready, listOf(SimCard(1, SimRole.PERSONAL))))
            assertEquals(
                R.string.no_work_sim_personal,
                reason(enabled, ready.copy(sims = listOf(sim, other)), listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.PERSONAL))),
            )
            assertEquals(R.string.no_work_sim_new, reason(enabled, ready.copy(sims = listOf(sim, other)), listOf(SimCard(1, SimRole.PERSONAL))))
        }
        assertEquals(R.string.inactive_switched_off, reason(false, ready, work))
        assertEquals(null, reason(true, ready, work))
    }

    @Test
    fun `while inactive, work calls are not rejected yet when switched on, as Padla starts by itself, and not rejected when switched off`() {
        assertEquals(R.string.inactive_pending, inactiveConsequence(enabled = true))
        assertEquals(R.string.status_inactive_summary, inactiveConsequence(enabled = false))
    }
}
