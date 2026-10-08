package io.github.lechaosx.padla

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek.SATURDAY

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

    private fun List<CallerRule>.insertionIndex(callers: Callers) = insertionIndex(CallerRule(callers, CallerKind.WORK))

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
        assertEquals(List(5) { null }, unreachable(stranger, jana, bossContact, clients, Callers.Contacts))
    }

    @Test
    fun `a rule for the same callers as an earlier one is never reached`() {
        assertEquals(
            listOf(null, 0, null, 2, null, 4, null, 6),
            unreachable(boss, Callers.Number("+420777000111"), jana, Callers.Contact("jana", "Jana N."), clients, Callers.Label("Clients"), Callers.Unknown, Callers.Unknown),
        )
    }

    @Test
    fun `all contacts above a label or a contact shadow them`() {
        assertEquals(
            listOf(null, 0, 0, 0, null),
            unreachable(Callers.Contacts, family, boss, jana, stranger),
        )
    }

    @Test
    fun `a label above the number of a contact with that label shadows it`() {
        assertEquals(listOf(null, 0), unreachable(clients, boss))
        assertEquals(List(2) { null }, unreachable(family, boss))
    }

    @Test
    fun `a label above a contact with that label shadows it`() {
        assertEquals(listOf(null, 0), unreachable(family, jana))
        assertEquals(List(2) { null }, unreachable(clients, jana))
    }

    @Test
    fun `a contact above one of its numbers shadows it`() {
        assertEquals(listOf(null, 0), unreachable(bossContact, boss))
        assertEquals(List(2) { null }, unreachable(jana, boss))
    }

    @Test
    fun `a number above a contact shadows it only when it is the contact's only number`() {
        assertEquals(listOf(null, 0), unreachable(boss, bossContact))
        assertEquals(List(3) { null }, unreachable(Callers.Number(janaMobile), Callers.Number(janaHome), jana))
    }

    @Test
    fun `unknown numbers never shadow a contact`() {
        assertEquals(List(2) { null }, unreachable(Callers.Unknown, jana))
    }

    @Test
    fun `a contact that is gone is not shadowed`() {
        assertEquals(List(2) { null }, unreachable(Callers.Contacts, gone))
    }

    @Test
    fun `unknown numbers above a number that no contact has shadow it`() {
        assertEquals(listOf(null, 0, null), unreachable(Callers.Unknown, stranger, boss))
    }

    @Test
    fun `a rule with a span shadows no rule below it, as calls outside the span go on`() {
        val tonight = CallerRule(Callers.Contacts, CallerKind.PERSONAL, from = at(SATURDAY, "18:00"), until = at(SATURDAY, "23:00"))
        val untilTonight = CallerRule(boss, CallerKind.PERSONAL, until = at(SATURDAY, "23:00"))

        assertEquals(List(3) { null }, unreachable(listOf(tonight, untilTonight) + rules(jana), callers, numbers, digitsMatch))
    }

    @Test
    fun `a rule with a span is shadowed by an earlier rule without one`() {
        val tonight = CallerRule(jana, CallerKind.PERSONAL, from = at(SATURDAY, "18:00"))

        assertEquals(listOf(null, 0), unreachable(rules(Callers.Contacts) + tonight, callers, numbers, digitsMatch))
    }

    @Test
    fun `a new rule with a span goes just above the first rule without one for the same callers`() {
        val tonight = { callers: Callers -> CallerRule(callers, CallerKind.PERSONAL, from = at(SATURDAY, "18:00")) }
        val rules = rules(boss, clients, Callers.Contacts, Callers.Unknown)

        assertEquals(2, rules.insertionIndex(tonight(Callers.Contacts)))
        assertEquals(3, rules.insertionIndex(tonight(Callers.Unknown)))
        assertEquals(1, rules.insertionIndex(tonight(clients)))
        assertEquals(4, rules.insertionIndex(tonight(family)))
        assertEquals(0, rules.insertionIndex(tonight(boss)))
    }

    @Test
    fun `what the rules add up to groups the callers by kind in list order, without rules that never decide or have not started`() {
        val now = at(SATURDAY, "12:00")
        val rules = listOf(
            CallerRule(boss, CallerKind.PERSONAL, id = 1),
            CallerRule(clients, CallerKind.WORK, id = 2),
            CallerRule(jana, CallerKind.PERSONAL, until = at(SATURDAY, "21:00"), id = 3),
            CallerRule(family, CallerKind.BLOCKED, from = at(SATURDAY, "18:00"), id = 4),
            CallerRule(stranger, CallerKind.WORK_OWN_HOURS, id = 5),
            CallerRule(gone, CallerKind.WORK, id = 6),
            CallerRule(Callers.Unknown, CallerKind.BLOCKED, id = 7),
        )
        val unreachable = listOf(null, null, null, null, null, 1, null)

        assertEquals(
            listOf(
                CallerKind.PERSONAL to listOf(rules[0], rules[2]),
                CallerKind.WORK to listOf(rules[1]),
                CallerKind.WORK_OWN_HOURS to listOf(rules[4]),
                CallerKind.BLOCKED to listOf(rules[6]),
            ),
            outcomes(rules, unreachable, now),
        )
        // Until the contacts are read, no rule counts as never deciding.
        assertEquals(listOf(rules[1], rules[5]), outcomes(rules, null, now).toMap()[CallerKind.WORK])
        assertEquals(emptyList<Pair<CallerKind, List<CallerRule>>>(), outcomes(emptyList(), emptyList(), now))
    }
}
