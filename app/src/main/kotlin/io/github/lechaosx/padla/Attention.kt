package io.github.lechaosx.padla

/**
 * Something outside Padla that broke its setup, so that it could decide calls other than as the user set it up, one for
 * each screen that fixes it.
 */
sealed interface Problem {
    /** The [sims] in the phone without a role, whose calls Padla does not screen. */
    data class NewSims(val sims: List<Sim>) : Problem

    /** The [callers] of rules that can let calls ring but no longer find them in the contacts. */
    data class LostCallers(val callers: List<Callers>) : Problem
}

/**
 * The problems while Padla is switched on and has the [readiness] to screen calls, as Inactive otherwise says what it
 * lacks: the [newSims], and the callers of rules that can let calls ring whose contact is one of the [gone] ones with no
 * number known, or whose label none of the phone's [labels] has, each null while the contacts cannot be read.
 */
fun Config.problems(readiness: Readiness, newSims: List<Sim>, gone: Set<String>?, labels: List<String>?): List<Problem> {
    if (!enabled || readiness != Readiness.READY) return emptyList()
    val lost = rules.filter { it.kind != CallerKind.BLOCKED }.map { it.callers }.filter { callers ->
        when (callers) {
            // The last known numbers keep letting the contact's calls ring.
            is Callers.Contact -> gone != null && callers.key in gone && callers.numbers.isEmpty()
            is Callers.Label -> labels != null && callers.title !in labels
            else -> false
        }
    }.distinctBy { (it as? Callers.Contact)?.key ?: it }
    return listOfNotNull(
        Problem.NewSims(newSims).takeIf { newSims.isNotEmpty() },
        Problem.LostCallers(lost).takeIf { lost.isNotEmpty() },
    )
}
