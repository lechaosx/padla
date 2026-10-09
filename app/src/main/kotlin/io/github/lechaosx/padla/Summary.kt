package io.github.lechaosx.padla

import android.content.Context
import java.time.Instant
import kotlinx.serialization.Serializable

val Duty.ringing get() = this == Duty.WORK || this == Duty.OVERTIME
val Duty.rejecting get() = this == Duty.BREAK || this == Duty.OFF

/**
 * What the last refresh saw: the [state] the surfaces show and its [duty], both null before the first refresh;
 * [summarizedUntil], the epoch milliseconds up to which rejected calls are summarized; whether Padla is [setUp], as a
 * refresh saw that it could screen calls once, which ends its first setup; whether Padla [askedToNotify]; and the epoch
 * milliseconds of the calls that rang [unscreened] where Padla would have rejected them, until a summary counts them.
 */
@Serializable
data class Observed(
    val duty: Duty? = null,
    val summarizedUntil: Long = 0,
    val state: GlobalState? = null,
    val setUp: Boolean = false,
    val askedToNotify: Boolean = false,
    val clock: Clock? = null,
    val unscreened: List<Long> = emptyList(),
)

/** Notes that Padla has the [readiness] to screen calls, which ends first setup for good; a seen duty does not, as a switched-on Padla has one also before. */
fun Observed.seenReady(readiness: Readiness) = copy(setUp = setUp || readiness == Readiness.READY)

/** The rejected [calls] a summary lists, newest first, and the epoch milliseconds of the [unscreened] calls it counts. */
data class Summary(val calls: List<ScreenedCall>, val unscreened: List<Long>)

/**
 * Observes [duty] at [now], in epoch milliseconds. When work calls ring again after being rejected, also as Padla is
 * switched off, the rejected [calls] and the unscreened calls since the last summary are due for a new one, which leaves
 * the unscreened calls.
 */
fun Observed.observe(duty: Duty, now: Long, calls: List<ScreenedCall>): Pair<Observed, Summary?> {
    if (this.duty == null) return copy(duty = duty, summarizedUntil = now) to null
    if (!this.duty.rejecting || !(duty.ringing || duty == Duty.INACTIVE)) return copy(duty = duty) to null
    val due = calls.filter { it.decision.reject && it.at > summarizedUntil }
    val rang = unscreened.filter { it > summarizedUntil }
    // The watermark is the newest summarized call rather than now: the journal records a call only after
    // responding to it, so one rejected just before now may not be in [calls] yet.
    val until = (due.map { it.at } + rang).maxOrNull() ?: summarizedUntil
    val summary = Summary(due, rang).takeIf { due.isNotEmpty() || rang.isNotEmpty() }
    return copy(duty = duty, summarizedUntil = until, unscreened = unscreened.filter { it > until }) to summary
}

/** The calls Padla could not screen as of [now], without those older than the journal keeps calls. */
fun Observed.keptUnscreened(now: Instant): Observed = copy(unscreened = unscreened.filter { it >= now.minus(RETENTION).toEpochMilli() })

/** Notes that a call at [at] rang where Padla would have rejected it. */
suspend fun Context.noteUnscreened(at: Long) {
    observed.updateData { it.copy(unscreened = it.unscreened + at) }
}
