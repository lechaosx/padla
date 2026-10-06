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

@Serializable
enum class Mode { WORKING_HOURS, ALWAYS_ALLOWED, ALWAYS_REJECTED, OWN_HOURS }

/** When a group of callers or a single number may reach the user; [hours] apply in [Mode.OWN_HOURS]. */
@Serializable
data class Availability(val mode: Mode = Mode.WORKING_HOURS, val hours: Schedule = Schedule.DEFAULT)

@Serializable
data class NumberRule(val number: String, val name: String? = null, val availability: Availability)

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
    NOT_WORK_SIM(false),
    WORK(false),
    BREAK(true),
    OFF_DUTY(true),
    OVERTIME(false),
    NUMBER_ALWAYS_ALLOWED(false),
    NUMBER_ALWAYS_REJECTED(true),
    NUMBER_OWN_HOURS(false),
    NUMBER_OUTSIDE_OWN_HOURS(true),
    CONTACT_ALWAYS_ALLOWED(false),
    CONTACT_ALWAYS_REJECTED(true),
    CONTACT_OWN_HOURS(false),
    CONTACT_OUTSIDE_OWN_HOURS(true),
    UNKNOWN_ALWAYS_ALLOWED(false),
    UNKNOWN_ALWAYS_REJECTED(true),
    UNKNOWN_OWN_HOURS(false),
    UNKNOWN_OUTSIDE_OWN_HOURS(true),
}

/** Decides a call that arrives on [subId], where [workSubId] is the resolved work SIM, null while there is none. */
fun decide(
    config: Config,
    workSubId: Int?,
    subId: Int?,
    number: String,
    known: Boolean,
    now: LocalDateTime,
    sameNumber: (String, String) -> Boolean,
): Decision {
    if (!config.enabled) return Decision.PADLA_OFF
    if (subId == null) return Decision.SIM_UNKNOWN
    if (subId != workSubId) return Decision.NOT_WORK_SIM
    val global = when (config.globalState(now).duty) {
        Duty.INACTIVE -> Decision.PADLA_OFF
        Duty.WORK -> Decision.WORK
        Duty.BREAK -> Decision.BREAK
        Duty.OFF -> Decision.OFF_DUTY
        Duty.OVERTIME -> Decision.OVERTIME
    }
    val rule = config.numbers.firstOrNull { number.isNotEmpty() && sameNumber(it.number, number) }
    return when {
        rule != null -> rule.availability.resolve(
            now, global, Decision.NUMBER_ALWAYS_ALLOWED, Decision.NUMBER_ALWAYS_REJECTED, Decision.NUMBER_OWN_HOURS, Decision.NUMBER_OUTSIDE_OWN_HOURS,
        )
        known -> config.contacts.resolve(
            now, global, Decision.CONTACT_ALWAYS_ALLOWED, Decision.CONTACT_ALWAYS_REJECTED, Decision.CONTACT_OWN_HOURS, Decision.CONTACT_OUTSIDE_OWN_HOURS,
        )
        else -> config.unknownNumbers.resolve(
            now, global, Decision.UNKNOWN_ALWAYS_ALLOWED, Decision.UNKNOWN_ALWAYS_REJECTED, Decision.UNKNOWN_OWN_HOURS, Decision.UNKNOWN_OUTSIDE_OWN_HOURS,
        )
    }
}

private fun Availability.resolve(
    now: LocalDateTime,
    global: Decision,
    always: Decision,
    never: Decision,
    inHours: Decision,
    outsideHours: Decision,
) = when (mode) {
    Mode.WORKING_HOURS -> global
    Mode.ALWAYS_ALLOWED -> always
    Mode.ALWAYS_REJECTED -> never
    Mode.OWN_HOURS -> if (hours.isWorkingAt(now)) inHours else outsideHours
}
