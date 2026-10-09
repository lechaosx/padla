package io.github.lechaosx.padla

import android.content.Context
import java.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Something outside Padla that could make it decide calls other than as the user set it up, one per root cause. */
sealed interface Cause {
    /** The [sims] in the phone without a role, whose calls Padla does not screen. */
    data class NewSims(val sims: List<Sim>) : Cause

    /** The [callers] of rules that can let calls ring but no longer find them in the contacts. */
    data class LostCallers(val callers: List<Callers>) : Cause

    /** The [calls] that rang because Padla could not screen them, by the epoch milliseconds they arrived at. */
    data class Unscreened(val calls: List<Long>) : Cause
}

/**
 * What needs attention while Padla is switched on, one cause each: the [newSims], unless its [readiness] lacks a Work or
 * Mixed SIM card, as Inactive then asks for their roles; the callers of rules that can let calls ring whose contact is
 * one of the [gone] ones with no number known, or whose label none of the phone's [labels] has, each null while the
 * contacts cannot be read; and the [unscreened] calls.
 */
fun Config.causes(readiness: Readiness, newSims: List<Sim>, gone: Set<String>?, labels: List<String>?, unscreened: List<Long>): List<Cause> {
    if (!enabled) return emptyList()
    val lost = rules.filter { it.kind != CallerKind.BLOCKED }.map { it.callers }.filter { callers ->
        when (callers) {
            // The last known numbers keep letting the contact's calls ring.
            is Callers.Contact -> gone != null && callers.key in gone && callers.numbers.isEmpty()
            is Callers.Label -> labels != null && callers.title !in labels
            else -> false
        }
    }.distinctBy { (it as? Callers.Contact)?.key ?: it }
    return listOfNotNull(
        Cause.NewSims(newSims).takeIf { newSims.isNotEmpty() && readiness != Readiness.NO_WORK_SIM },
        Cause.LostCallers(lost).takeIf { lost.isNotEmpty() },
        Cause.Unscreened(unscreened).takeIf { unscreened.isNotEmpty() },
    )
}

/** The calls Padla could not screen as of [now], without those older than the journal keeps calls. */
fun Observed.keptUnscreened(now: Instant): Observed = copy(unscreened = unscreened.filter { it >= now.minus(RETENTION).toEpochMilli() })

/** Notes that a call at [at] rang because Padla could not screen it. */
suspend fun Context.noteUnscreened(at: Long) {
    observed.updateData { it.copy(unscreened = it.unscreened + at) }
}

/** Notes that the user saw the calls Padla could not screen [until] then, as they opened or dismissed the notification that said so. */
suspend fun Context.seenUnscreened(until: Long) = withContext(NonCancellable) {
    observed.updateData { it.copy(unscreened = it.unscreened.filter { at -> at > until }) }
    refresh()
}
