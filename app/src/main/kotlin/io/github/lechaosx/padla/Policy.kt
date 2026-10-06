package io.github.lechaosx.padla

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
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

/** When callers may reach the user; [hours] apply in [Mode.OWN_HOURS]. */
@Serializable
data class Availability(val mode: Mode = Mode.WORKING_HOURS, val hours: Schedule = Schedule.DEFAULT)

/** The callers a rule applies to. */
@Serializable
sealed interface Callers {
    /** Calls from [number]; [name] is the contact's name when the number was picked from contacts. */
    @Serializable
    @SerialName("number")
    data class Number(val number: String, val name: String? = null) : Callers

    /** Contacts with the contact label (group) titled [title], in any account. */
    @Serializable
    @SerialName("label")
    data class Label(val title: String) : Callers

    @Serializable
    @SerialName("contacts")
    data object Contacts : Callers

    /** Callers not in contacts, including withheld numbers. */
    @Serializable
    @SerialName("unknown")
    data object Unknown : Callers
}

@Serializable
data class CallerRule(val callers: Callers, val availability: Availability)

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
    NEW_SIM(false),

    // Stored under its earlier name, so older journal entries still read.
    @SerialName("NOT_WORK_SIM")
    PERSONAL_SIM(false),
    NOT_WORK_CALLER(false),
    WORK(false),
    BREAK(true),
    OFF_DUTY(true),
    OVERTIME(false),
    NUMBER_ALWAYS_ALLOWED(false),
    NUMBER_ALWAYS_REJECTED(true),
    NUMBER_OWN_HOURS(false),
    NUMBER_OUTSIDE_OWN_HOURS(true),
    LABEL_ALWAYS_ALLOWED(false),
    LABEL_ALWAYS_REJECTED(true),
    LABEL_OWN_HOURS(false),
    LABEL_OUTSIDE_OWN_HOURS(true),
    CONTACT_ALWAYS_ALLOWED(false),
    CONTACT_ALWAYS_REJECTED(true),
    CONTACT_OWN_HOURS(false),
    CONTACT_OUTSIDE_OWN_HOURS(true),
    UNKNOWN_ALWAYS_ALLOWED(false),
    UNKNOWN_ALWAYS_REJECTED(true),
    UNKNOWN_OWN_HOURS(false),
    UNKNOWN_OUTSIDE_OWN_HOURS(true),
}

/** The [decision] on a call and, when a label rule made it, that label's title. */
data class Verdict(val decision: Decision, val label: String? = null)

/**
 * Decides a call that arrives on [subId], null if the SIM is unidentified, from a caller who is a contact ([known])
 * with the contact [labels]. A number's rule decides first, then the label rules, then the rule for all contacts or
 * for unknown numbers, and then the role of the SIM.
 */
fun decide(
    config: Config,
    subId: Int?,
    number: String,
    known: Boolean,
    labels: Set<String>,
    now: LocalDateTime,
    sameNumber: (String, String) -> Boolean,
): Verdict {
    if (!config.enabled) return Verdict(Decision.PADLA_OFF)
    if (subId == null) return Verdict(Decision.SIM_UNKNOWN)
    val role = config.sims.find { it.subId == subId }?.role ?: return Verdict(Decision.NEW_SIM)
    if (role == SimRole.PERSONAL) return Verdict(Decision.PERSONAL_SIM)
    val global = when (config.globalState(now).duty) {
        Duty.INACTIVE -> Decision.PADLA_OFF
        Duty.WORK -> Decision.WORK
        Duty.BREAK -> Decision.BREAK
        Duty.OFF -> Decision.OFF_DUTY
        Duty.OVERTIME -> Decision.OVERTIME
    }
    val byNumber = config.rules.firstOrNull { rule ->
        val callers = rule.callers
        callers is Callers.Number && number.isNotEmpty() && sameNumber(callers.number, number)
    }
    if (byNumber != null) {
        return Verdict(
            byNumber.availability.resolve(
                now, global, Decision.NUMBER_ALWAYS_ALLOWED, Decision.NUMBER_ALWAYS_REJECTED, Decision.NUMBER_OWN_HOURS, Decision.NUMBER_OUTSIDE_OWN_HOURS,
            ),
        )
    }
    val byLabel = config.rules.mapNotNull { rule -> (rule.callers as? Callers.Label)?.title?.takeIf { it in labels }?.let { it to rule.availability } }
    labelVerdict(byLabel, now, global)?.let { return it }
    val group = config.rules.firstOrNull { it.callers == if (known) Callers.Contacts else Callers.Unknown }?.availability
    return Verdict(
        when {
            group != null && known -> group.resolve(
                now, global, Decision.CONTACT_ALWAYS_ALLOWED, Decision.CONTACT_ALWAYS_REJECTED, Decision.CONTACT_OWN_HOURS, Decision.CONTACT_OUTSIDE_OWN_HOURS,
            )
            group != null -> group.resolve(
                now, global, Decision.UNKNOWN_ALWAYS_ALLOWED, Decision.UNKNOWN_ALWAYS_REJECTED, Decision.UNKNOWN_OWN_HOURS, Decision.UNKNOWN_OUTSIDE_OWN_HOURS,
            )
            role == SimRole.WORK -> global
            else -> Decision.NOT_WORK_CALLER
        },
    )
}

/**
 * Decides by the rules of a caller's [labels], each a title and its availability. The strongest mode decides: always
 * rejected, then always allowed, then own hours, open if any of those labels' hours are, then the working hours.
 */
private fun labelVerdict(labels: List<Pair<String, Availability>>, now: LocalDateTime, global: Decision): Verdict? {
    fun first(mode: Mode) = labels.firstOrNull { it.second.mode == mode }?.first
    first(Mode.ALWAYS_REJECTED)?.let { return Verdict(Decision.LABEL_ALWAYS_REJECTED, it) }
    first(Mode.ALWAYS_ALLOWED)?.let { return Verdict(Decision.LABEL_ALWAYS_ALLOWED, it) }
    val own = labels.filter { it.second.mode == Mode.OWN_HOURS }
    if (own.isNotEmpty()) {
        val open = own.firstOrNull { it.second.hours.isWorkingAt(now) }
        return if (open != null) Verdict(Decision.LABEL_OWN_HOURS, open.first) else Verdict(Decision.LABEL_OUTSIDE_OWN_HOURS, own.first().first)
    }
    return first(Mode.WORKING_HOURS)?.let { Verdict(global, it) }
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
