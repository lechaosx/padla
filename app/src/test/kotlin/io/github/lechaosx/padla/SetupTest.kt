package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupTest {
    private val sim = Sim(1, slot = 0, carrier = "T-Mobile CZ", number = null)
    private val ready = Setup(screening = true, permissions = true, phoneNumbers = false, notifications = false, sims = listOf(sim))

    @Test
    fun `a present work or mixed SIM makes Padla ready without notifications or phone numbers`() {
        assertEquals(Readiness.READY, ready.readiness(listOf(SimCard(1, SimRole.WORK))))
        assertEquals(Readiness.READY, ready.readiness(listOf(SimCard(1, SimRole.MIXED))))
    }

    @Test
    fun `screening needs the role and the permissions`() {
        assertEquals(Readiness.SETUP, ready.copy(screening = false).readiness(listOf(SimCard(1, SimRole.WORK))))
        assertEquals(Readiness.SETUP, ready.copy(permissions = false, sims = emptyList()).readiness(listOf(SimCard(1, SimRole.WORK))))
    }

    @Test
    fun `without a SIM nothing is screened`() {
        assertEquals(Readiness.NO_SIM, ready.copy(sims = emptyList()).readiness(listOf(SimCard(1, SimRole.WORK))))
    }

    @Test
    fun `personal, new, and absent SIMs leave nothing to screen`() {
        assertEquals(Readiness.NO_WORK_SIM, ready.readiness(listOf(SimCard(1, SimRole.PERSONAL))))
        assertEquals(Readiness.NO_WORK_SIM, ready.readiness(emptyList()))
        assertEquals(Readiness.NO_WORK_SIM, ready.readiness(listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.WORK))))
    }

    @Test
    fun `while Padla cannot screen calls it says why and what to do, whether it is switched on or not`() {
        val other = Sim(2, slot = 1, carrier = "O2 CZ", number = null)
        fun reason(enabled: Boolean, setup: Setup, stored: List<SimCard>) = inactiveReason(enabled, setup.readiness(stored), simCards(stored, setup.sims))

        for (enabled in listOf(true, false)) {
            assertEquals(listOf(R.string.inactive_setup), reason(enabled, ready.copy(screening = false), listOf(SimCard(1, SimRole.WORK))))
            assertEquals(listOf(R.string.inactive_no_sim), reason(enabled, ready.copy(sims = emptyList()), emptyList()))
            assertEquals(listOf(R.string.no_work_sim_personal_one, R.string.inactive_no_work_sim), reason(enabled, ready, listOf(SimCard(1, SimRole.PERSONAL))))
            assertEquals(
                listOf(R.string.no_work_sim_personal, R.string.inactive_no_work_sim),
                reason(enabled, ready.copy(sims = listOf(sim, other)), listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.PERSONAL))),
            )
            assertEquals(listOf(R.string.no_work_sim_new, R.string.inactive_no_work_sim), reason(enabled, ready, emptyList()))
        }
        assertEquals(listOf(R.string.master_summary), reason(false, ready, listOf(SimCard(1, SimRole.WORK))))
        assertEquals(emptyList<Int>(), reason(true, ready, listOf(SimCard(1, SimRole.WORK))))
    }

    @Test
    fun `while inactive, a switched-on Padla says that it starts by itself once it can, and a switched-off one that work calls are not rejected`() {
        assertEquals(R.string.inactive_pending_setup, inactiveSummary(true, Readiness.SETUP))
        assertEquals(R.string.inactive_pending_no_sim, inactiveSummary(true, Readiness.NO_SIM))
        assertEquals(R.string.inactive_pending_sim, inactiveSummary(true, Readiness.NO_WORK_SIM))
        for (readiness in Readiness.entries) assertEquals(R.string.status_inactive_summary, inactiveSummary(false, readiness))
    }
}
