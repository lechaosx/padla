package io.github.lechaosx.padla

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

internal val RETENTION = Duration.ofDays(30)

/** How far back the main screen tops up the calls of the latest period off with calls of earlier periods. */
private val TOP_UP = Duration.ofHours(24)

private const val RECENT_CALLS = 3

/**
 * A continuous stretch from [start], in epoch milliseconds, in which work calls kept one fate: rejected, ringing, or
 * not screened while Padla is off. The global state was each of [duties] in turn, such as Break and then Clocked out.
 */
@Serializable
data class Period(val start: Long, val duties: List<Duty>)

private fun sameFate(a: Duty, b: Duty) = a.ringing == b.ringing && a.rejecting == b.rejecting

/** The periods once the global state is [duty] from [at]: the latest one goes on while work calls keep their fate. */
private fun List<Period>.entered(duty: Duty, at: Long): List<Period> {
    val last = lastOrNull() ?: return listOf(Period(at, listOf(duty)))
    // A change no later than the latest start is one already recorded by a refresh that stopped before storing what it
    // saw, or one under a clock set back.
    if (last.duties.last() == duty || at <= last.start) return this
    return if (sameFate(last.duties.last(), duty)) dropLast(1) + last.copy(duties = last.duties + duty) else this + Period(at, listOf(duty))
}

/**
 * The journal as a refresh at [now] keeps it with [config]: the period of the current state recorded and, while the clock
 * is [trusted], periods after now dropped and entries older than the retention removed. [seen] is the state the previous
 * refresh showed, null before the first one.
 */
fun Journal.refreshed(config: Config, seen: GlobalState?, now: Instant, zone: ZoneId, trusted: Boolean): Journal {
    fun epoch(time: LocalDateTime) = time.atZone(zone).toInstant().toEpochMilli()
    val local = LocalDateTime.ofInstant(now, zone)
    // Periods from after now were recorded under a clock set ahead, and never happened, unless the clock is what jumped back.
    var periods = if (trusted) periods.filter { it.start <= now.toEpochMilli() } else periods
    // Every change to the configuration refreshes, so the changes of state that the previous refresh scheduled but no
    // refresh saw, as after a lost alarm, happened as the configuration says.
    var change = seen?.until
    while (change != null && change <= local) {
        val state = config.globalState(change)
        periods = periods.entered(state.duty, epoch(change))
        change = state.until
    }
    periods = periods.entered(config.globalState(local).duty, now.toEpochMilli())
    // A clock just set back from ahead may still be wrong, so its time removes nothing.
    if (!trusted || this.periods.any { it.start > now.toEpochMilli() }) return copy(periods = periods)
    val cutoff = now.minus(RETENTION).toEpochMilli()
    return Journal(
        calls = calls.filter { it.at >= cutoff },
        periods = periods.filterIndexed { i, _ -> (periods.getOrNull(i + 1)?.start ?: Long.MAX_VALUE) > cutoff },
    )
}

/** The rejected [calls] of a [period], newest first, which lasted [until] the next period started, or null while current. */
data class PeriodCalls(val period: Period, val until: Long?, val calls: List<ScreenedCall>)

/** The periods with rejected calls, newest first. A call from before the first period counts in that period. */
fun Journal.byPeriod(): List<PeriodCalls> = periods.indices.reversed().mapNotNull { i ->
    val from = if (i == 0) Long.MIN_VALUE else periods[i].start
    val until = periods.getOrNull(i + 1)?.start
    calls.filter { it.at >= from && (until == null || it.at < until) }
        .takeIf { it.isNotEmpty() }
        ?.let { PeriodCalls(periods[i], until, it) }
}

/**
 * What the main screen shows of the rejected calls: the newest [calls] since the latest period in which work calls were
 * rejected, topped up with calls of earlier periods from the last day. They came between the start of a period, [since],
 * and the end of a period, [until], or the current period while null. Without calls, nothing was rejected [since], null
 * without a period in which work calls were rejected.
 */
data class Recent(val calls: List<ScreenedCall>, val since: Long?, val until: Long?)

fun Journal.recent(now: Long): Recent {
    val anchor = periods.indexOfLast { it.duties.first().rejecting }.takeIf { it >= 0 }
    val start = anchor?.let { periods[it].start }
    val end = anchor?.let { periods.getOrNull(it + 1)?.start }
    val topUp = now - TOP_UP.toMillis()
    val shown = calls.filter { start != null && it.at >= start || it.at >= topUp }.take(RECENT_CALLS)
    val oldest = shown.lastOrNull()?.let { call -> (periods.lastOrNull { it.start <= call.at } ?: periods.firstOrNull())?.start }
    return Recent(
        calls = shown,
        since = listOfNotNull(start, oldest).minOrNull(),
        until = end?.takeIf { shown.none { it.at >= end } },
    )
}

/**
 * The journal with [restored] calls in their place by time, as when they are recorded or their deletion is undone. A call
 * already in it stays once, so each call in the journal is distinct.
 */
fun Journal.withCalls(restored: List<ScreenedCall>): Journal = copy(calls = (calls + restored).distinct().sortedByDescending { it.at })

/** The journal without the [deleted] calls, and those of them it had, which undoing the deletion restores. */
fun Journal.withoutCalls(deleted: List<ScreenedCall>): Pair<Journal, List<ScreenedCall>> {
    val removed = calls.filter { it in deleted }
    return copy(calls = calls - removed.toSet()) to removed
}
