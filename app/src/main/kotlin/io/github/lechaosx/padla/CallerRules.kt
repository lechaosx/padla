package io.github.lechaosx.padla

import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

/**
 * Who a caller is: a work caller by the working hours or by their own, a personal caller who always rings, or a blocked
 * work caller, whom the user never wants to talk to.
 */
@Serializable
enum class CallerKind { WORK, WORK_OWN_HOURS, PERSONAL, BLOCKED }

/** The callers a rule applies to. */
@Serializable
sealed interface Callers {
    @Serializable
    @SerialName("number")
    data class Number(val number: String) : Callers

    /**
     * Calls from any number of the contact with the lookup [key], also numbers added later; [name] is its name when the
     * rule was made, for when the contact cannot be read, and [numbers] its numbers when the rule was last stored, for
     * when the contact is gone.
     */
    @Serializable
    @SerialName("contact")
    data class Contact(val key: String, val name: String, val numbers: List<String> = emptyList()) : Callers

    /** Contacts with the contact label (group) titled [title], in any account. */
    @Serializable
    @SerialName("label")
    data class Label(val title: String) : Callers

    @Serializable
    @SerialName("contacts")
    data object Contacts : Callers

    /** Callers not in contacts, including withheld numbers. */
    @Serializable
    @SerialName("unknown")
    data object Unknown : Callers
}

/**
 * The [callers] are of [kind]; [hours] are their own hours, kept while another kind is chosen. The rule applies from
 * [from] until [until], either open if null.
 */
@Serializable
data class CallerRule(
    val callers: Callers,
    val kind: CallerKind,
    val hours: List<Weekly> = listOf(NINE_TO_FIVE),
    @Serializable(with = LocalDateTimeSerializer::class) val from: LocalDateTime? = null,
    @Serializable(with = LocalDateTimeSerializer::class) val until: LocalDateTime? = null,
    @Required val id: Long = 0,
)

/** Whether the rule applies at any time, as it has no span or its span started and has no end. */
val CallerRule.permanent get() = from == null && until == null

fun CallerRule.appliesAt(time: LocalDateTime) = (from == null || time >= from) && (until == null || time < until)

/**
 * Who calls from a number: whether a contact has it ([known]), the [Callers.Contact.key]s of the contact rules whose
 * contacts have it, the titles of those contacts' contact [labels], and the keys of the contact rules whose contacts are
 * [gone] from the contacts.
 */
data class Caller(
    val known: Boolean,
    val contacts: Set<String> = emptySet(),
    val labels: Set<String> = emptySet(),
    val gone: Set<String> = emptySet(),
)

/** Whether a call from [number], an empty one if withheld, by [caller] is one of these callers. */
fun Callers.matches(number: String, caller: Caller, sameNumber: (String, String) -> Boolean): Boolean = when (this) {
    is Callers.Number -> number.isNotEmpty() && sameNumber(this.number, number)
    is Callers.Contact -> key in caller.contacts
    is Callers.Label -> title in caller.labels
    Callers.Contacts -> caller.known
    Callers.Unknown -> !caller.known
}

/** Whether a call from [number] is from one of the last known numbers of a contact rule's contact that is gone for [caller]. */
fun Callers.matchesLastKnown(number: String, caller: Caller, sameNumber: (String, String) -> Boolean): Boolean =
    this is Callers.Contact && key in caller.gone && number.isNotEmpty() && numbers.any { sameNumber(it, number) }

/** The rules with the [numbers] of their contacts by lookup key, as last known. */
fun Config.withContactNumbers(numbers: Map<String, List<String>>): Config = copy(
    rules = rules.map { rule ->
        val callers = rule.callers
        if (callers is Callers.Contact) numbers[callers.key]?.let { rule.copy(callers = callers.copy(numbers = it)) } ?: rule else rule
    },
)

/**
 * Where a new [rule] goes: a number first, as no other source is narrower, a contact below the numbers at the top, and
 * any other source last. A rule with a span goes no lower than just above the first rule without one for the same
 * callers, which would otherwise keep it from ever deciding.
 */
fun List<CallerRule>.insertionIndex(rule: CallerRule): Int {
    val index = when (rule.callers) {
        is Callers.Number -> 0
        is Callers.Contact -> indexOfFirst { it.callers !is Callers.Number }.takeIf { it >= 0 } ?: size
        else -> size
    }
    if (rule.permanent) return index
    return indexOfFirst { it.callers == rule.callers && it.permanent }.takeIf { it in 0 until index } ?: index
}

/** The rules with the one with [id] moved before the one with [before], or last if null or no longer there. */
fun List<CallerRule>.movedBefore(id: Long, before: Long?): List<CallerRule> {
    val rule = find { it.id == id } ?: return this
    val rest = filter { it.id != id }
    val index = rest.indexOfFirst { it.id == before }.takeIf { before != null && it >= 0 } ?: rest.size
    return rest.toMutableList().apply { add(index, rule) }
}

fun List<CallerRule>.moved(from: Int, to: Int): List<CallerRule> = toMutableList().apply { add(to, removeAt(from)) }

/**
 * For each rule, the earlier rule that matches every caller it could match, so that it never decides; null while it
 * can. A contact rule's callers are the current [numbers] of its contact. A rule with a span lets calls outside it go
 * on, so it keeps no rule from deciding.
 */
fun unreachable(rules: List<CallerRule>, caller: (String) -> Caller, numbers: (String) -> List<String>, sameNumber: (String, String) -> Boolean): List<Int?> =
    rules.indices.map { index ->
        val earlier = rules.take(index)
        fun first(covers: (Callers) -> Boolean) = earlier.indexOfFirst { it.permanent && covers(it.callers) }.takeIf { it >= 0 }
        when (val callers = rules[index].callers) {
            // A number has one caller, so any earlier rule that matches that caller covers it.
            is Callers.Number -> first { it.matches(callers.number, caller(callers.number), sameNumber) }
            // A contact without numbers matches no call, so no earlier rule can be said to cover it.
            is Callers.Contact -> numbers(callers.key).takeIf { it.isNotEmpty() }
                ?.let { numbers -> first { earlier -> numbers.all { earlier.matches(it, caller(it), sameNumber) } } }
            is Callers.Label -> first { it == Callers.Contacts || it == callers }
            Callers.Contacts, Callers.Unknown -> first { it == callers }
        }
    }

/**
 * What the [rules] add up to at [now]: for each kind of caller, from those who always ring to those who never do, the
 * rules of that kind that can decide, in list order. Rules that [unreachable] says never decide and rules outside their
 * span are left out; without [unreachable], as before the contacts are read, no rule counts as never deciding.
 */
fun outcomes(rules: List<CallerRule>, unreachable: List<Int?>?, now: LocalDateTime): List<Pair<CallerKind, List<CallerRule>>> =
    listOf(CallerKind.PERSONAL, CallerKind.WORK, CallerKind.WORK_OWN_HOURS, CallerKind.BLOCKED)
        .map { kind -> kind to rules.filterIndexed { i, rule -> rule.kind == kind && unreachable?.getOrNull(i) == null && rule.appliesAt(now) } }
        .filter { it.second.isNotEmpty() }
