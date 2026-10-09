package io.github.lechaosx.padla

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * What the rules [above] a rule, by their indices, leave of it from now on: nothing, so that it [never] applies, or only
 * moments at which work calls would ring or be rejected without it as it says, so that it [changesNothing].
 */
data class HourCheck(val above: List<Int>, val never: Boolean, val changesNothing: Boolean)

/** A rule at [index] that shares moments with another, all of the other's moments if [inside]. */
data class Overlap(val index: Int, val inside: Boolean)

/** The moments from [start], which is the first, until [end] at which the global state may change. */
private fun Config.boundaries(start: LocalDateTime, end: LocalDateTime) = listOf(start) + hours.edges(start, end)

/** The moments of the rule at [index] that count from [now] on: the rest of an exception, or a week of a weekly one after every exception ended. */
private fun Config.reach(index: Int, now: LocalDateTime): Pair<LocalDateTime, LocalDateTime> = when (val time = hours[index].`when`) {
    is Once -> maxOf(time.from, now) to (time.until ?: hours.horizon(now))
    is Weekly -> now to hours.horizon(now)
}

/** The starts of the stretches from [start] until [end] that the rule at [index] covers; the state is constant within each. */
private fun Config.covered(index: Int, start: LocalDateTime, end: LocalDateTime) =
    if (start >= end) emptyList() else boundaries(start, end).filter { hours[index].`when`.covers(it) }

/**
 * For each rule, which rules above it decide some of its moments from [now] on, and whether it decides anything. Working
 * days make one plan whatever their order, so only exceptions above take moments from them, and working days within
 * other working days change nothing. An exception without an end is a manual switch rather than a plan, so it keeps no
 * other rule from applying or changing anything.
 */
fun Config.hourChecks(now: LocalDateTime): List<HourCheck> = hours.indices.map { index ->
    val rule = hours[index]
    val (start, end) = reach(index, now)
    val moments = covered(index, start, end)
    val switches = hours.filter { it.once?.until == null && it.`when` is Once }
    val above = hours.take(index).indices
        .filter { other -> hours[other] !in switches && (rule.`when` is Once || hours[other].`when` is Once) && moments.any { hours[other].`when`.covers(it) } }
    val left = moments.filter { time -> above.none { hours[it].`when`.covers(time) } }
    val without = hours - rule - switches.toSet()
    HourCheck(
        above,
        never = moments.isNotEmpty() && left.isEmpty(),
        changesNothing = left.isNotEmpty() && left.all { without.availableAt(it) == rule.available },
    )
}

/** The exceptions below the exception at [index] that share some of its moments from [now] on. */
fun Config.overlapsBelow(index: Int, now: LocalDateTime): List<Overlap> {
    if (hours[index].`when` !is Once) return emptyList()
    val (start, end) = reach(index, now)
    val moments = covered(index, start, end)
    return (index + 1 until hours.size).filter { hours[it].`when` is Once }.mapNotNull { other ->
        val shared = moments.filter { hours[other].`when`.covers(it) }
        if (shared.isEmpty()) null else Overlap(other, inside = shared.size == moments.size)
    }
}

/** From minute [start] until minute [end] of a day, the state is [duty]. */
data class Stretch(val start: Int, val end: Int, val duty: Duty)

/** When on [date] work calls ring or are stopped by a break, whether or not Padla is on, as stretches of its minutes. */
fun Config.dayPlan(date: LocalDate): List<Stretch> {
    val midnight = date.atStartOfDay()
    val end = midnight.plusDays(1)
    fun minute(time: LocalDateTime) = Duration.between(midnight, time).toMinutes().toInt()
    val times = boundaries(midnight, end)
    return times.zip(times.drop(1) + end) { start, until -> Stretch(minute(start), minute(until), dutyAt(start)) }
        .fold(emptyList<Stretch>()) { merged, stretch ->
            val last = merged.lastOrNull()
            if (last?.duty == stretch.duty) merged.dropLast(1) + last.copy(end = stretch.end) else merged + stretch
        }
        .filter { it.duty != Duty.OFF }
}

/**
 * The row of a week chart for the weekday of [date], one of the seven days from [now] on: each of its moments is that
 * weekday and time's next occurrence, so on today's row the moments before now are the same weekday next week.
 */
fun Config.comingPlan(date: LocalDate, now: LocalDateTime): List<Stretch> {
    if (date != now.toLocalDate()) return dayPlan(date)
    val minute = now.hour * 60 + now.minute
    fun List<Stretch>.clipped(from: Int, to: Int) =
        mapNotNull { Stretch(maxOf(it.start, from), minOf(it.end, to), it.duty).takeIf { clipped -> clipped.start < clipped.end } }
    return (dayPlan(date.plusWeeks(1)).clipped(0, minute) + dayPlan(date).clipped(minute, MINUTES_PER_DAY))
        .fold(emptyList()) { merged, stretch ->
            val last = merged.lastOrNull()
            if (last?.duty == stretch.duty && last.end == stretch.start) merged.dropLast(1) + last.copy(end = stretch.end) else merged + stretch
        }
}

/** Where a new [rule] takes effect: an exception at the top, and working days at the top of the others, below the last exception. */
fun List<HourRule>.insertionIndex(rule: HourRule): Int = if (rule.`when` is Once) 0 else indexOfLast { it.`when` is Once } + 1

/** Stores [rule] with a new id where it takes effect, and returns where that is. */
fun Config.withNewHourRule(rule: HourRule): Pair<Config, Int> {
    val index = hours.insertionIndex(rule)
    return copy(hours = hours.toMutableList().apply { add(index, rule.copy(id = nextId)) }, nextId = nextId + 1) to index
}

/**
 * The configuration as of [now]: without the exceptions and caller rules whose spans ended, as they can no longer apply,
 * and without the starts of caller rules that passed, so that a started rule without an end is one that always applies.
 */
fun Config.withoutPast(now: LocalDateTime): Config = copy(
    hours = hours.filter { (it.once?.until ?: LocalDateTime.MAX) > now },
    rules = rules.filter { it.until == null || it.until > now }.map { if (it.from != null && it.from <= now) it.copy(from = null) else it },
)

/** [INACTIVE] while Padla is switched off; otherwise Work, Break, Clocked out (OFF), or Overtime. */
@Serializable
enum class Duty { INACTIVE, WORK, BREAK, OFF, OVERTIME }

/** The global [duty] lasts [until] it next changes, or forever if null. */
@Serializable
data class GlobalState(val duty: Duty, @Serializable(with = LocalDateTimeSerializer::class) val until: LocalDateTime?)

/**
 * The state at [time] while Padla is on. The plan, the working days, says Work or Clocked out; where all the rules
 * together say otherwise, it is a break or overtime.
 */
private fun Config.dutyAt(time: LocalDateTime): Duty {
    val planned = hours.plan.availableAt(time)
    val available = hours.availableAt(time)
    return when {
        planned && available -> Duty.WORK
        planned -> Duty.BREAK
        available -> Duty.OVERTIME
        else -> Duty.OFF
    }
}

fun Config.globalState(now: LocalDateTime): GlobalState {
    if (!enabled) return GlobalState(Duty.INACTIVE, null)
    val duty = dutyAt(now)
    return GlobalState(duty, hours.edges(now, hours.horizon(now)).firstOrNull { dutyAt(it) != duty })
}

/**
 * The next moment at which work calls switch between ringing and being rejected, or null if they never do. After the
 * horizon the rules repeat weekly, so a fate kept until then is kept for good, as under an exception without an end
 * that the plan's states alternate below.
 */
fun Config.fateChange(now: LocalDateTime): LocalDateTime? {
    if (!enabled) return null
    val ringing = dutyAt(now).ringing
    return hours.edges(now, hours.horizon(now)).firstOrNull { dutyAt(it).ringing != ringing }
}

/**
 * Switches Padla on, or switches work calls between ringing and being rejected until the plan next changes: the
 * deciding exceptions are removed while they end by then or have no end, and if that is not enough, a new one from the
 * minute of [now] decides until then from the top, or until switched back when the plan never changes. Without a plan
 * change, only an exception without an end is removed. Does nothing unless the global state is still [seen], so a
 * stale control never acts on a newer state.
 */
fun Config.toggle(now: LocalDateTime, seen: Duty): Config {
    if (globalState(now).duty != seen) return this
    if (seen == Duty.INACTIVE) return copy(enabled = true)
    val next = hours.plan.nextChangeAfter(now)
    var ended = this
    while (ended.dutyAt(now).ringing == seen.ringing) {
        // An exception without an end lasts until switched back, so switching back ends it. Without a plan change, a
        // planned exception stays under the switch, so that switching back restores it.
        val deciding = ended.hours.decidingAt(now)?.takeIf { rule -> rule.once?.let { it.until == null || next != null && it.until <= next } == true } ?: break
        ended = ended.copy(hours = ended.hours - deciding)
    }
    if (ended.dutyAt(now).ringing != seen.ringing) return ended
    return ended.withNewHourRule(HourRule(Once(now.truncatedTo(ChronoUnit.MINUTES), next, !seen.ringing))).first
}

/**
 * Whether work calls keep their fate at [now] until the user switches back, as an exception without an end decides it
 * and they keep it [fateUntil] never.
 */
fun Config.untilSwitchedBack(now: LocalDateTime, fateUntil: LocalDateTime? = fateChange(now)): Boolean =
    enabled && fateUntil == null && hours.decidingAt(now)?.once?.let { it.until == null } == true

@Serializable
enum class Decision(val reject: Boolean) {
    PADLA_OFF(false),
    SIM_UNKNOWN(false),
    NEW_SIM(false),
    PERSONAL_SIM(false),
    WORK(false),
    BREAK(true),
    OFF_DUTY(true),
    OVERTIME(false),
    OWN_HOURS(false),
    OUTSIDE_OWN_HOURS(true),
    PERSONAL(false),
    BLOCKED(true),
}

/** The [decision] on a call and the callers of the rule that made it, null for everyone else or when no rule applies. */
data class Verdict(val decision: Decision, val rule: Callers? = null)

/**
 * Decides a call from [number], empty if withheld, by [caller] that arrives on [subId], null if the SIM is unidentified,
 * while Padla has the [readiness] to screen calls, by the role of its SIM card.
 */
fun decide(
    config: Config,
    readiness: Readiness,
    subId: Int?,
    number: String,
    caller: Caller,
    now: LocalDateTime,
    sameNumber: (String, String) -> Boolean,
): Verdict {
    if (!config.enabled || readiness != Readiness.READY) return Verdict(Decision.PADLA_OFF)
    if (subId == null) return Verdict(Decision.SIM_UNKNOWN)
    val role = config.sims.find { it.subId == subId }?.role ?: return Verdict(Decision.NEW_SIM)
    return decide(config, role, number, caller, now, sameNumber)
}

/**
 * Decides a call from [number], empty if withheld, by [caller] that arrives on a SIM card of [role]. The first rule that
 * matches the caller decides; everyone else is a work caller on a Work SIM and a personal one on a Mixed SIM. A contact
 * rule whose contact is gone matches its last known numbers only where it lets the call ring.
 */
fun decide(config: Config, role: SimRole, number: String, caller: Caller, now: LocalDateTime, sameNumber: (String, String) -> Boolean): Verdict {
    if (role == SimRole.PERSONAL) return Verdict(Decision.PERSONAL_SIM)
    // A withheld number is no contact's.
    val who = if (number.isEmpty()) Caller(known = false) else caller
    fun decision(kind: CallerKind, rule: CallerRule?) = when (kind) {
        CallerKind.WORK -> when (config.globalState(now).duty) {
            Duty.INACTIVE -> Decision.PADLA_OFF
            Duty.WORK -> Decision.WORK
            Duty.BREAK -> Decision.BREAK
            Duty.OFF -> Decision.OFF_DUTY
            Duty.OVERTIME -> Decision.OVERTIME
        }
        CallerKind.WORK_OWN_HOURS -> if (rule != null && rule.hours.coversAt(now)) Decision.OWN_HOURS else Decision.OUTSIDE_OWN_HOURS
        CallerKind.PERSONAL -> Decision.PERSONAL
        CallerKind.BLOCKED -> Decision.BLOCKED
    }
    return config.rules.asSequence().filter { it.appliesAt(now) }.firstNotNullOfOrNull { rule ->
        val verdict = Verdict(decision(rule.kind, rule), rule.callers)
        when {
            rule.callers.matches(number, who, sameNumber) -> verdict
            // A gone contact's numbers may belong to someone else by now, so they may only keep calls ringing.
            rule.callers.matchesLastKnown(number, who, sameNumber) -> verdict.takeIf { !it.decision.reject }
            else -> null
        }
    } ?: Verdict(decision(if (role == SimRole.WORK) CallerKind.WORK else CallerKind.PERSONAL, null))
}
