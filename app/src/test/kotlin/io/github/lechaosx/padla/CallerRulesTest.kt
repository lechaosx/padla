package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test

class CallerRulesTest {
    private val bossNumber = "+420 777 000 111"
    private val janaMobile = "+420 602 000 333"
    private val janaHome = "+420 233 000 444"
    private val boss = Callers.Number(bossNumber)
    private val stranger = Callers.Number("+420 608 000 222")
    private val bossContact = Callers.Contact("boss", "Boss")
    private val jana = Callers.Contact("jana", "Jana")
    private val gone = Callers.Contact("gone", "Former colleague")
    private val clients = Callers.Label("Clients")
    private val family = Callers.Label("Family")
    private val digitsMatch = { a: String, b: String -> a.filter(Char::isDigit) == b.filter(Char::isDigit) }

    /** The boss is a contact labeled Clients with one number, Jana one labeled Family with two; anyone else is unknown. */
    private val callers = { number: String ->
        when {
            digitsMatch(number, bossNumber) -> Caller(known = true, contacts = setOf("boss"), labels = setOf("Clients"))
            digitsMatch(number, janaMobile) || digitsMatch(number, janaHome) -> Caller(known = true, contacts = setOf("jana"), labels = setOf("Family"))
            else -> Caller(known = false)
        }
    }
    private val numbers = { key: String ->
        when (key) {
            "boss" -> listOf(bossNumber)
            "jana" -> listOf(janaMobile, janaHome)
            else -> emptyList()
        }
    }

    private fun rules(vararg callers: Callers) = callers.map { CallerRule(it, CallerKind.WORK) }

    private fun unreachable(vararg callers: Callers) = unreachable(rules(*callers), this.callers, numbers, digitsMatch)

    @Test
    fun `a new number rule goes first, a contact below the numbers at the top, and any other rule last`() {
        val rules = rules(boss, jana, stranger, clients, Callers.Contacts)

        assertEquals(0, rules.insertionIndex(stranger))
        assertEquals(1, rules.insertionIndex(bossContact))
        assertEquals(5, rules.insertionIndex(family))
        assertEquals(5, rules.insertionIndex(Callers.Unknown))
        assertEquals(0, rules(clients).insertionIndex(bossContact))
        assertEquals(1, rules(boss).insertionIndex(bossContact))
        assertEquals(0, emptyList<CallerRule>().insertionIndex(family))
    }

    @Test
    fun `moving a rule shifts the rules between`() {
        val rules = rules(boss, stranger, clients, Callers.Contacts)

        assertEquals(rules(stranger, clients, boss, Callers.Contacts), rules.moved(0, 2))
        assertEquals(rules(Callers.Contacts, boss, stranger, clients), rules.moved(3, 0))
        assertEquals(rules, rules.moved(1, 1))
    }

    @Test
    fun `rules that can still decide are reachable`() {
        assertEquals(List(6) { emptyList<Int>() }, unreachable(stranger, jana, bossContact, clients, Callers.Contacts))
    }

    @Test
    fun `a rule for the same callers as an earlier one is never reached`() {
        assertEquals(
            listOf(emptyList(), listOf(0), emptyList(), listOf(2), emptyList(), listOf(4), emptyList(), listOf(6), emptyList()),
            unreachable(boss, Callers.Number("+420777000111"), jana, Callers.Contact("jana", "Jana N."), clients, Callers.Label("Clients"), Callers.Unknown, Callers.Unknown),
        )
    }

    @Test
    fun `all contacts above a label or a contact shadow them`() {
        assertEquals(
            listOf(emptyList(), listOf(0), listOf(0), listOf(0), emptyList(), emptyList()),
            unreachable(Callers.Contacts, family, boss, jana, stranger),
        )
    }

    @Test
    fun `a label above the number of a contact with that label shadows it`() {
        assertEquals(listOf(emptyList(), listOf(0), emptyList()), unreachable(clients, boss))
        assertEquals(List(3) { emptyList<Int>() }, unreachable(family, boss))
    }

    @Test
    fun `a label above a contact with that label shadows it`() {
        assertEquals(listOf(emptyList(), listOf(0), emptyList()), unreachable(family, jana))
        assertEquals(List(3) { emptyList<Int>() }, unreachable(clients, jana))
    }

    @Test
    fun `a contact above one of its numbers shadows it`() {
        assertEquals(listOf(emptyList(), listOf(0), emptyList()), unreachable(bossContact, boss))
        assertEquals(List(3) { emptyList<Int>() }, unreachable(jana, boss))
    }

    @Test
    fun `a number above a contact shadows it only when it is the contact's only number`() {
        assertEquals(listOf(emptyList(), listOf(0), emptyList()), unreachable(boss, bossContact))
        assertEquals(List(4) { emptyList<Int>() }, unreachable(Callers.Number(janaMobile), Callers.Number(janaHome), jana))
    }

    @Test
    fun `unknown numbers never shadow a contact`() {
        assertEquals(List(3) { emptyList<Int>() }, unreachable(Callers.Unknown, jana))
    }

    @Test
    fun `a contact that is gone is not shadowed`() {
        assertEquals(List(3) { emptyList<Int>() }, unreachable(Callers.Contacts, gone))
    }

    @Test
    fun `unknown numbers above a number that no contact has shadow it`() {
        assertEquals(listOf(emptyList(), listOf(0), emptyList(), emptyList()), unreachable(Callers.Unknown, stranger, boss))
    }

    @Test
    fun `all contacts and unknown numbers together leave no one else`() {
        assertEquals(
            listOf(emptyList(), emptyList(), listOf(1), listOf(0, 1)),
            unreachable(Callers.Unknown, Callers.Contacts, Callers.Label("Nobody")),
        )
    }
}
