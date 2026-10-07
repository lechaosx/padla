package io.github.lechaosx.padla

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DateTimeException
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

object LocalDateTimeSerializer : KSerializer<LocalDateTime> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDateTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDateTime =
        try {
            LocalDateTime.parse(decoder.decodeString())
        } catch (e: DateTimeException) {
            throw SerializationException("Invalid date and time", e)
        }
}

/**
 * The user is [available] for work calls, or not, from [from] until [until], whatever the working hours say. Its [id]
 * is given when it is stored, in the order overrides are made.
 */
@Serializable
data class Override(
    val available: Boolean,
    @Serializable(with = LocalDateTimeSerializer::class) val from: LocalDateTime,
    @Serializable(with = LocalDateTimeSerializer::class) val until: LocalDateTime,
    @Required val id: Long = 0,
) {
    val length: Duration get() = Duration.between(from, until)

    fun covers(time: LocalDateTime) = time >= from && time < until
}

/** Whether the override at [index] wins over the one at [other] where both apply. */
private fun List<Override>.wins(index: Int, other: Int): Boolean {
    val length = this[index].length.compareTo(this[other].length)
    return length < 0 || length == 0 && this[index].id > this[other].id
}

/** The override that decides at [time]: the shortest one covering it, and of equally long ones the newest. */
fun List<Override>.inForce(time: LocalDateTime): Override? =
    indices.filter { this[it].covers(time) }.reduceOrNull { best, it -> if (wins(it, best)) it else best }?.let(::get)

/** The overrides that win over one during the rest of its span, [by] their indices, and whether they leave it no moment ([whole]). */
data class Cover(val by: List<Int>, val whole: Boolean)

/** For each override, which others win over it from [now] on. */
fun List<Override>.covers(now: LocalDateTime): List<Cover> = indices.map { index ->
    val start = maxOf(this[index].from, now)
    val end = this[index].until
    val by = indices.filter { it != index && wins(it, index) && this[it].from < end && this[it].until > start }
    var reached = start
    by.map { this[it] }.sortedBy { it.from }.forEach { if (it.from <= reached) reached = maxOf(reached, it.until) }
    Cover(by, whole = by.isNotEmpty() && reached >= end)
}

/** Stores [override] with a new id, newer than every override before it. */
fun Config.withNewOverride(override: Override): Config = copy(overrides = overrides + override.copy(id = nextId), nextId = nextId + 1)

/**
 * The configuration as of [now]: without the overrides and rules whose spans ended, as they can no longer apply, and
 * without the starts of rules that passed, so that a started rule without an end is one that always applies.
 */
fun Config.withoutPast(now: LocalDateTime): Config = copy(
    overrides = overrides.filter { it.until > now },
    rules = rules.filter { it.until == null || it.until > now }.map { if (it.from != null && it.from <= now) it.copy(from = null) else it },
)

/** [INACTIVE] while Padla is switched off; otherwise Work, Break, Clocked out (OFF), or Overtime. */
@Serializable
enum class Duty { INACTIVE, WORK, BREAK, OFF, OVERTIME }

/** The global [duty] lasts [until] it next changes, or forever if null. */
@Serializable
data class GlobalState(val duty: Duty, @Serializable(with = LocalDateTimeSerializer::class) val until: LocalDateTime?)

/** The state at [time] while Padla is on: the schedule's, unless an override makes the user available or not. */
private fun Config.dutyAt(time: LocalDateTime): Duty {
    val working = hours.isWorkingAt(time)
    return when (overrides.inForce(time)?.available) {
        null -> if (working) Duty.WORK else Duty.OFF
        true -> if (working) Duty.WORK else Duty.OVERTIME
        false -> if (working) Duty.BREAK else Duty.OFF
    }
}

fun Config.globalState(now: LocalDateTime): GlobalState {
    if (!enabled) return GlobalState(Duty.INACTIVE, null)
    val duty = dutyAt(now)
    var time = now
    // Each transition of the schedule changes the state, so this passes at most the boundaries of the overrides.
    while (true) {
        val next = (overrides.flatMap { listOf(it.from, it.until) } + listOfNotNull(hours.nextTransitionAfter(time))).filter { it > time }.minOrNull()
        if (next == null || dutyAt(next) != duty) return GlobalState(duty, next)
        time = next
    }
}

/**
 * The next moment at which work calls switch between ringing and being rejected, or null if they never do. Overrides
 * end, and after them the states of the schedule alternate, so this ends.
 */
fun Config.fateChange(now: LocalDateTime): LocalDateTime? {
    val state = globalState(now)
    if (state.duty == Duty.INACTIVE) return null
    var until = state.until
    while (until != null) {
        val next = globalState(until)
        if (next.duty.ringing != state.duty.ringing) return until
        until = next.until
    }
    return null
}

/**
 * Switches Padla on, or switches work calls between ringing and being rejected until the schedule's next transition:
 * the deciding overrides are removed while they end by then, and if that is not enough, a new one from the minute of
 * [now] decides until then. Does nothing unless the global state is still [seen], so a stale control never acts on a
 * newer state.
 */
fun Config.toggle(now: LocalDateTime, seen: Duty): Config {
    if (globalState(now).duty != seen) return this
    if (seen == Duty.INACTIVE) return copy(enabled = true)
    val next = hours.nextTransitionAfter(now)
    var ended = this
    while (ended.dutyAt(now).ringing == seen.ringing) {
        val deciding = ended.overrides.inForce(now)?.takeIf { next == null || it.until <= next } ?: break
        ended = ended.copy(overrides = ended.overrides - deciding)
    }
    if (ended.dutyAt(now).ringing != seen.ringing) return ended
    // The override deciding now ends after the next transition, so it is longer than the new one, which wins.
    return if (next == null) this else ended.withNewOverride(Override(!seen.ringing, now.truncatedTo(ChronoUnit.MINUTES), next))
}

/** Whether a toggle can switch the [duty] that the global state has at [now], as one needs a schedule that changes. */
fun Config.canToggle(duty: Duty, now: LocalDateTime): Boolean =
    duty == Duty.INACTIVE || duty == Duty.BREAK || duty == Duty.OVERTIME || hours.nextTransitionAfter(now) != null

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
 * Decides a call from [number], empty if withheld, by [caller] that arrives on [subId], null if the SIM is
 * unidentified. The first rule that matches the caller decides; everyone else is a work caller on a Work SIM and a
 * personal one on a Mixed SIM.
 */
fun decide(
    config: Config,
    subId: Int?,
    number: String,
    caller: Caller,
    now: LocalDateTime,
    sameNumber: (String, String) -> Boolean,
): Verdict {
    if (!config.enabled) return Verdict(Decision.PADLA_OFF)
    if (subId == null) return Verdict(Decision.SIM_UNKNOWN)
    val role = config.sims.find { it.subId == subId }?.role ?: return Verdict(Decision.NEW_SIM)
    if (role == SimRole.PERSONAL) return Verdict(Decision.PERSONAL_SIM)
    val rule = config.rules.firstOrNull { it.appliesAt(now) && it.callers.matches(number, caller, sameNumber) }
    val decision = when (rule?.kind ?: if (role == SimRole.WORK) CallerKind.WORK else CallerKind.PERSONAL) {
        CallerKind.WORK -> when (config.globalState(now).duty) {
            Duty.INACTIVE -> Decision.PADLA_OFF
            Duty.WORK -> Decision.WORK
            Duty.BREAK -> Decision.BREAK
            Duty.OFF -> Decision.OFF_DUTY
            Duty.OVERTIME -> Decision.OVERTIME
        }
        CallerKind.WORK_OWN_HOURS -> if (rule != null && rule.hours.isWorkingAt(now)) Decision.OWN_HOURS else Decision.OUTSIDE_OWN_HOURS
        CallerKind.PERSONAL -> Decision.PERSONAL
        CallerKind.BLOCKED -> Decision.BLOCKED
    }
    return Verdict(decision, rule?.callers)
}
