package io.github.lechaosx.padla

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
     * rule was made, for when the contact cannot be read.
     */
    @Serializable
    @SerialName("contact")
    data class Contact(val key: String, val name: String) : Callers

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

/** The [callers] are of [kind]; [hours] are their own hours, kept while another kind is chosen. */
@Serializable
data class CallerRule(val callers: Callers, val kind: CallerKind, val hours: Schedule = Schedule.DEFAULT)

/**
 * Who calls from a number: whether a contact has it ([known]), the [Callers.Contact.key]s of the contact rules whose
 * contacts have it, and the titles of those contacts' contact [labels].
 */
data class Caller(val known: Boolean, val contacts: Set<String> = emptySet(), val labels: Set<String> = emptySet())

/** Whether a call from [number], an empty one if withheld, by [caller] is one of these callers. */
fun Callers.matches(number: String, caller: Caller, sameNumber: (String, String) -> Boolean): Boolean = when (this) {
    is Callers.Number -> number.isNotEmpty() && sameNumber(this.number, number)
    is Callers.Contact -> key in caller.contacts
    is Callers.Label -> title in caller.labels
    Callers.Contacts -> caller.known
    Callers.Unknown -> !caller.known
}

/**
 * Where a new rule for [callers] goes: a number first, as no other source is narrower, a contact below the numbers at the
 * top, and any other source last.
 */
fun List<CallerRule>.insertionIndex(callers: Callers): Int = when (callers) {
    is Callers.Number -> 0
    is Callers.Contact -> indexOfFirst { it.callers !is Callers.Number }.takeIf { it >= 0 } ?: size
    else -> size
}

fun List<CallerRule>.moved(from: Int, to: Int): List<CallerRule> = toMutableList().apply { add(to, removeAt(from)) }

/**
 * For each rule, and last for everyone else, the earlier rules that together match every caller it could match, so
 * that it never decides; empty while it can. A contact rule's callers are the current [numbers] of its contact.
 */
fun unreachable(rules: List<CallerRule>, caller: (String) -> Caller, numbers: (String) -> List<String>, sameNumber: (String, String) -> Boolean): List<List<Int>> =
    (0..rules.size).map { index ->
        val earlier = rules.take(index).map { it.callers }
        fun first(covers: (Callers) -> Boolean) = listOfNotNull(earlier.indexOfFirst(covers).takeIf { it >= 0 })
        when (val callers = rules.getOrNull(index)?.callers) {
            // A number has one caller, so any earlier rule that matches that caller covers it.
            is Callers.Number -> first { it.matches(callers.number, caller(callers.number), sameNumber) }
            // A contact without numbers matches no call, so no earlier rule can be said to cover it.
            is Callers.Contact -> numbers(callers.key).takeIf { it.isNotEmpty() }
                ?.let { numbers -> first { earlier -> numbers.all { earlier.matches(it, caller(it), sameNumber) } } }
                .orEmpty()
            is Callers.Label -> first { it == Callers.Contacts || it == callers }
            Callers.Contacts, Callers.Unknown -> first { it == callers }
            // Everyone else: every caller is a contact or not, so only rules for both leave no one.
            null -> (first { it == Callers.Contacts } + first { it == Callers.Unknown }).sorted().takeIf { it.size == 2 }.orEmpty()
        }
    }
