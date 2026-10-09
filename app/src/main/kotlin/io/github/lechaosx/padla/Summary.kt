package io.github.lechaosx.padla

import kotlinx.serialization.Serializable

val Duty.ringing get() = this == Duty.WORK || this == Duty.OVERTIME
val Duty.rejecting get() = this == Duty.BREAK || this == Duty.OFF

/**
 * What the last refresh saw: the [state] the surfaces show and its [duty], both null before the first refresh;
 * [summarizedUntil], the epoch milliseconds up to which rejected calls are summarized; whether Padla is [setUp], as a
 * refresh saw that it could screen calls once, which ends its first setup; whether Padla [askedToNotify]; and the epoch
 * milliseconds of the calls that rang [unscreened] because Padla could not screen them, until the user sees them.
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

/**
 * Observes [duty] at [now], in epoch milliseconds. When work calls ring again after being rejected, also as Padla is
 * switched off, the rejected [calls] since the last summary are due for a new one.
 */
fun Observed.observe(duty: Duty, now: Long, calls: List<ScreenedCall>): Pair<Observed, List<ScreenedCall>> {
    if (this.duty == null) return copy(duty = duty, summarizedUntil = now) to emptyList()
    if (!this.duty.rejecting || !(duty.ringing || duty == Duty.INACTIVE)) return copy(duty = duty) to emptyList()
    val due = calls.filter { it.decision.reject && it.at > summarizedUntil }
    // The watermark is the newest summarized call rather than now: the journal records a call only after
    // responding to it, so one rejected just before now may not be in [calls] yet.
    return copy(duty = duty, summarizedUntil = due.maxOfOrNull { it.at } ?: summarizedUntil) to due
}
