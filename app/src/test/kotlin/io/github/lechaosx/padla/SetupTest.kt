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
}
