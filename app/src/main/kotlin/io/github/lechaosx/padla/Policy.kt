package io.github.lechaosx.padla

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DateTimeException
import java.time.LocalDateTime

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

/** The user's [duty] that replaces the global schedule's state [until] the schedule's next transition. */
@Serializable
data class Override(val duty: Duty, @Serializable(with = LocalDateTimeSerializer::class) val until: LocalDateTime)

/** [INACTIVE] while Padla is switched off; otherwise Work, Break, Clocked out (OFF), or Overtime. */
@Serializable
enum class Duty { INACTIVE, WORK, BREAK, OFF, OVERTIME }

/** The global [duty] lasts [until] it next changes, or forever if null. */
@Serializable
data class GlobalState(val duty: Duty, @Serializable(with = LocalDateTimeSerializer::class) val until: LocalDateTime?)

fun Config.globalState(now: LocalDateTime): GlobalState {
    if (!enabled) return GlobalState(Duty.INACTIVE, null)
    override?.takeIf { now < it.until }?.let { return GlobalState(it.duty, it.until) }
    return GlobalState(if (hours.isWorkingAt(now)) Duty.WORK else Duty.OFF, hours.nextTransitionAfter(now))
}

/**
 * The next moment at which work calls switch between ringing and being rejected, or null if they never do. An override
 * ends in a state of the schedule, and those alternate, so this passes at most two changes of state.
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
 * Switches Padla on, takes a break or starts overtime until the schedule's next transition, or cancels an
 * active override. Does nothing unless the global state is still [seen], so a stale control never acts on a newer state.
 */
fun Config.toggle(now: LocalDateTime, seen: Duty): Config {
    if (globalState(now).duty != seen) return this
    return when (seen) {
        Duty.INACTIVE -> copy(enabled = true, override = null)
        Duty.BREAK, Duty.OVERTIME -> copy(override = null)
        Duty.WORK, Duty.OFF -> {
            val until = hours.nextTransitionAfter(now) ?: return this
            copy(override = Override(if (seen == Duty.WORK) Duty.BREAK else Duty.OVERTIME, until))
        }
    }
}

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
    val rule = config.rules.firstOrNull { it.callers.matches(number, caller, sameNumber) }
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
