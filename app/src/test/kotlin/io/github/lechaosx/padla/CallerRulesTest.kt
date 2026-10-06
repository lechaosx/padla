package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test

class CallerRulesTest {
    private val boss = Callers.Number("+420 777 000 111", "Boss")
    private val stranger = Callers.Number("+420 608 000 222")
    private val clients = Callers.Label("Clients")
    private val family = Callers.Label("Family")
    private val digitsMatch = { a: String, b: String -> a.filter(Char::isDigit) == b.filter(Char::isDigit) }

    /** The boss is a contact labeled Clients; anyone else is unknown. */
    private val callers = { number: String -> if (digitsMatch(number, boss.number)) Caller(known = true, labels = setOf("Clients")) else Caller(known = false) }

    private fun rules(vararg callers: Callers) = callers.map { CallerRule(it, CallerKind.WORK) }

    private fun unreachable(vararg callers: Callers) = unreachable(rules(*callers), this.callers, digitsMatch)

    @Test
    fun `a new number rule goes first and any other rule last, just above everyone else`() {
        val rules = rules(clients, Callers.Contacts)

        assertEquals(0, rules.insertionIndex(stranger))
        assertEquals(2, rules.insertionIndex(family))
        assertEquals(2, rules.insertionIndex(Callers.Unknown))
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
        assertEquals(List(4) { emptyList<Int>() }, unreachable(boss, clients, Callers.Contacts))
    }

    @Test
    fun `a rule for the same callers as an earlier one is never reached`() {
        assertEquals(
            listOf(emptyList(), listOf(0), emptyList(), listOf(2), emptyList(), listOf(4), emptyList()),
            unreachable(boss, Callers.Number("+420777000111"), clients, Callers.Label("Clients"), Callers.Unknown, Callers.Unknown),
        )
    }

    @Test
    fun `all contacts above a label or a contact's number shadow them`() {
        assertEquals(listOf(emptyList(), listOf(0), listOf(0), emptyList(), emptyList()), unreachable(Callers.Contacts, family, boss, stranger))
    }

    @Test
    fun `a label above the number of a contact with that label shadows it`() {
        assertEquals(listOf(emptyList(), listOf(0), emptyList()), unreachable(clients, boss))
        assertEquals(List(3) { emptyList<Int>() }, unreachable(family, boss))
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
