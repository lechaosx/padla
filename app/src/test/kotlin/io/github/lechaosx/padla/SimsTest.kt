package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SimsTest {
    @Test
    fun `the only SIM is the work SIM whatever was chosen`() {
        assertEquals(3, workSim(stored = null, present = listOf(3)))
        assertEquals(3, workSim(stored = 1, present = listOf(3)))
    }

    @Test
    fun `with several SIMs the chosen one is the work SIM`() {
        assertEquals(2, workSim(stored = 2, present = listOf(1, 2)))
    }

    @Test
    fun `with several SIMs and no choice among them a choice is needed`() {
        assertNull(workSim(stored = null, present = listOf(1, 2)))
        assertNull(workSim(stored = 3, present = listOf(1, 2)))
    }

    @Test
    fun `without a SIM there is no work SIM`() {
        assertNull(workSim(stored = 1, present = emptyList()))
    }
}
