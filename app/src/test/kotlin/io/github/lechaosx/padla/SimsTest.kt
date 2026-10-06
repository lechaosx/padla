package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimsTest {
    private val work = Sim(1, slot = 0, carrier = "T-Mobile CZ", number = "+420 777 000 111")
    private val personal = Sim(2, slot = 1, carrier = "Vodafone CZ", number = null)
    private val workCard = SimCard(1, SimRole.WORK)
    private val personalCard = SimCard(2, SimRole.PERSONAL)

    @Test
    fun `present SIMs carry their stored role`() {
        val cards = simCards(listOf(workCard, personalCard), listOf(work, personal))

        assertEquals(listOf(work to workCard, personal to personalCard), cards.present)
        assertEquals(emptyList<SimCard>(), cards.absent)
        assertEquals(emptyList<Sim>(), cards.new)
    }

    @Test
    fun `a SIM without a stored role is new`() {
        val cards = simCards(listOf(workCard), listOf(work, personal))

        assertEquals(listOf(personal), cards.new)
        assertEquals(work to workCard, cards.present.first())
    }

    @Test
    fun `a removed SIM keeps its role and applies again when it returns`() {
        val removed = simCards(listOf(workCard, personalCard), listOf(personal))
        assertEquals(listOf(workCard), removed.absent)
        assertFalse(removed.screenable)

        val returned = simCards(listOf(workCard, personalCard), listOf(work, personal))
        assertEquals(emptyList<SimCard>(), returned.absent)
        assertTrue(returned.screenable)
    }

    @Test
    fun `a SIM card without a role is new and screens nothing`() {
        val cards = simCards(listOf(SimCard(1, role = null, number = "+420 605 111 222")), listOf(work))

        assertEquals(listOf(work), cards.new)
        assertFalse(cards.screenable)
    }

    @Test
    fun `a number can be entered before choosing a role and survives choosing one`() {
        val entered = Config().withNumber(2, "+420 605 111 222", personal)

        assertEquals(listOf(SimCard(2, role = null, number = "+420 605 111 222", carrier = "Vodafone CZ", slot = 1)), entered.sims)
        assertEquals(SimRole.WORK to "+420 605 111 222", entered.withRole(2, SimRole.WORK, personal).sims.single().let { it.role to it.number })
        assertEquals(null, entered.withNumber(2, null, personal).sims.single().number)
    }

    @Test
    fun `only a present work or mixed SIM is screenable`() {
        assertFalse(simCards(emptyList(), listOf(work)).screenable)
        assertFalse(simCards(listOf(personalCard), listOf(personal)).screenable)
        assertTrue(simCards(listOf(workCard), listOf(work)).screenable)
        assertTrue(simCards(listOf(SimCard(2, SimRole.MIXED)), listOf(personal)).screenable)
    }

    @Test
    fun `choosing a role remembers how the SIM was seen`() {
        val config = Config().withRole(1, SimRole.MIXED, work)

        assertEquals(listOf(SimCard(1, SimRole.MIXED, number = "+420 777 000 111", carrier = "T-Mobile CZ", slot = 0)), config.sims)
        assertEquals(listOf(SimCard(1, SimRole.WORK, number = "+420 777 000 111", carrier = "T-Mobile CZ", slot = 0)), config.withRole(1, SimRole.WORK, null).sims)
    }

    @Test
    fun `an absent SIM keeps what was last seen of it`() {
        val config = Config(sims = listOf(SimCard(1, SimRole.WORK, label = "Office", number = "+420 777 000 111", carrier = "Old", slot = 1)))

        assertEquals(config, config.withSeen(listOf(personal)))
        assertEquals(
            listOf(SimCard(1, SimRole.WORK, label = "Office", number = "+420 777 000 111", carrier = "T-Mobile CZ", slot = 0)),
            config.withSeen(listOf(work.copy(number = null))).sims,
        )
    }

    @Test
    fun `a new SIM is announced once`() {
        val asked = Observed().announced(asked = setOf(2), withRole = setOf(1))

        assertEquals(setOf(2), Observed().unannounced(setOf(2)))
        assertEquals(emptySet<Int>(), asked.unannounced(setOf(2)))
    }

    @Test
    fun `a new SIM counts as announced only once it was asked about`() {
        val notAsked = Observed().announced(asked = emptySet(), withRole = setOf(1))

        assertEquals(setOf(2), notAsked.unannounced(setOf(2)))
    }

    @Test
    fun `a forgotten SIM is announced again`() {
        val chosen = Observed().announced(asked = setOf(2), withRole = emptySet()).announced(asked = emptySet(), withRole = setOf(2))

        assertEquals(setOf(2), chosen.unannounced(setOf(2)))
    }
}
