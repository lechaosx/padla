package io.github.lechaosx.padla

import kotlinx.serialization.Serializable

val Duty.ringing get() = this == Duty.WORK || this == Duty.OVERTIME
val Duty.rejecting get() = this == Duty.BREAK || this == Duty.OFF

/**
 * What the last refresh saw: the [state] the surfaces show, null before the first refresh; the last [duty]
 * other than [Duty.INACTIVE], null until a refresh sees Padla enabled; [summarizedUntil], the epoch
 * milliseconds up to which rejected calls are summarized; the SIMs without a role already [announced]; whether
 * Padla is [setUp], as a refresh saw that it could screen calls once, which ends its first setup; and whether Padla
 * [askedToNotify].
 */
@Serializable
data class Observed(
    val duty: Duty? = null,
    val summarizedUntil: Long = 0,
    val state: GlobalState? = null,
    val announced: Set<Int> = emptySet(),
    val setUp: Boolean = false,
    val askedToNotify: Boolean = false,
    val clock: Clock? = null,
)

/** Notes that Padla has the [readiness] to screen calls, which ends first setup for good; a seen duty does not, as a switched-on Padla has one also before. */
fun Observed.seenReady(readiness: Readiness) = copy(setUp = setUp || readiness == Readiness.READY)

/**
 * Observes [duty] at [now], in epoch milliseconds. When work calls ring again after being rejected,
 * the rejected [calls] since the last summary are due for a new one.
 */
fun Observed.observe(duty: Duty, now: Long, calls: List<ScreenedCall>): Pair<Observed, List<ScreenedCall>> {
    // Switching Padla off and on in between still ends the rejecting.
    if (duty == Duty.INACTIVE) return this to emptyList()
    if (this.duty == null) return copy(duty = duty, summarizedUntil = now) to emptyList()
    if (!this.duty.rejecting || !duty.ringing) return copy(duty = duty) to emptyList()
    val due = calls.filter { it.decision.reject && it.at > summarizedUntil }
    // The watermark is the newest summarized call rather than now: the journal records a call only after
    // responding to it, so one rejected just before now may not be in [calls] yet.
    return copy(duty = duty, summarizedUntil = due.maxOfOrNull { it.at } ?: summarizedUntil) to due
}
