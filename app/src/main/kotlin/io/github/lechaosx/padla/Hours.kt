package io.github.lechaosx.padla

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object MinuteOfDaySerializer : KSerializer<LocalTime> {
    override val descriptor = PrimitiveSerialDescriptor("MinuteOfDay", PrimitiveKind.INT)
    override fun serialize(encoder: Encoder, value: LocalTime) = encoder.encodeInt(value.hour * 60 + value.minute)
    override fun deserialize(decoder: Decoder): LocalTime =
        try {
            LocalTime.ofSecondOfDay(decoder.decodeInt() * 60L)
        } catch (e: DateTimeException) {
            throw SerializationException("Invalid minute of day", e)
        }
}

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

const val MINUTES_PER_DAY = 24 * 60

@Serializable
data class Interval(
    @Serializable(with = MinuteOfDaySerializer::class) val start: LocalTime,
    @Serializable(with = MinuteOfDaySerializer::class) val end: LocalTime,
)

/** When an hour rule applies, in local wall-clock time. */
@Serializable
sealed interface When {
    fun covers(time: LocalDateTime): Boolean

    /** The moments after [start] and before [end] at which [covers] may change. */
    fun edges(start: LocalDateTime, end: LocalDateTime): List<LocalDateTime>
}

/**
 * Every week on [days], during each of [intervals]; one that ends at or before its start ends on the next day. As an
 * hour rule, these are working days: work calls always ring then, and a pause is the gap between intervals.
 */
@Serializable
@SerialName("weekly")
data class Weekly(val days: Set<DayOfWeek>, val intervals: List<Interval>) : When {
    override fun covers(time: LocalDateTime) =
        listOf(time.toLocalDate().minusDays(1), time.toLocalDate()).any { date -> spans(date).any { (start, end) -> time >= start && time < end } }

    override fun edges(start: LocalDateTime, end: LocalDateTime): List<LocalDateTime> =
        generateSequence(start.toLocalDate().minusDays(1)) { it.plusDays(1) }.takeWhile { it <= end.toLocalDate() }
            .flatMap { spans(it) }
            .flatMap { it.toList() }
            .filter { it > start && it < end }
            .toList()

    private fun spans(date: LocalDate): List<Pair<LocalDateTime, LocalDateTime>> =
        if (date.dayOfWeek !in days) {
            emptyList()
        } else {
            intervals.map { interval ->
                val endDate = if (interval.end > interval.start) date else date.plusDays(1)
                date.atTime(interval.start) to endDate.atTime(interval.end)
            }
        }
}

/** An exception from [from] until [until], or until switched back while null, during which the user is [available] for work calls or not. */
@Serializable
@SerialName("once")
data class Once(
    @Serializable(with = LocalDateTimeSerializer::class) val from: LocalDateTime,
    @Serializable(with = LocalDateTimeSerializer::class) val until: LocalDateTime?,
    val available: Boolean,
) : When {
    override fun covers(time: LocalDateTime) = time >= from && (until == null || time < until)

    override fun edges(start: LocalDateTime, end: LocalDateTime) = listOfNotNull(from, until).filter { it > start && it < end }
}

/** An hour rule that applies [when] it says. Its [id] is given when it is stored. */
@Serializable
data class HourRule(val `when`: When, @Required val id: Long = 0)

val HourRule.once get() = `when` as? Once

/** Whether work calls ring while this rule decides: always on working days, and as an exception says. */
val HourRule.available get() = once?.available ?: true

private val WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

/** Weekdays nine to five. */
val NINE_TO_FIVE = Weekly(WEEKDAYS, listOf(Interval(LocalTime.of(9, 0), LocalTime.of(17, 0))))

/** Weekdays ten to three, the working hours a new Padla starts with, as they leave the user most of the day. */
val TEN_TO_THREE = Weekly(WEEKDAYS, listOf(Interval(LocalTime.of(10, 0), LocalTime.of(15, 0))))

/** The rule that decides at [time]: the first one that covers it. */
fun List<HourRule>.decidingAt(time: LocalDateTime): HourRule? = firstOrNull { it.`when`.covers(time) }

/** Whether work calls ring at [time] by these rules; at any other time than they cover, they are rejected. */
fun List<HourRule>.availableAt(time: LocalDateTime) = decidingAt(time)?.available ?: false

/** The working days, which alone make the plan of the working hours: work calls ring whenever any of them covers a moment. */
val List<HourRule>.plan get() = filter { it.`when` is Weekly }

/** The moments after [start] and before [end] at which any of these rules may change what work calls do, in order. */
fun List<HourRule>.edges(start: LocalDateTime, end: LocalDateTime): List<LocalDateTime> =
    flatMap { it.`when`.edges(start, end) }.distinct().sorted()

/** A moment after [time] by which anything these rules do has happened at least once more since their last exception ended or started without an end. */
fun List<HourRule>.horizon(time: LocalDateTime): LocalDateTime =
    // After the last exception ends, or starts without an end, the rules repeat every week.
    (mapNotNull { rule -> rule.once?.let { it.until ?: it.from } } + time).max().plusDays(8)

/** The first moment after [time] at which [availableAt] changes, or null if it never does. */
fun List<HourRule>.nextChangeAfter(time: LocalDateTime): LocalDateTime? {
    val available = availableAt(time)
    return edges(time, horizon(time)).firstOrNull { availableAt(it) != available }
}

/** Whether the [weekly] own hours of a caller cover [time]. */
fun List<Weekly>.coversAt(time: LocalDateTime) = any { it.covers(time) }

/**
 * The indices of the intervals that share a moment with another one, on the same day or past midnight into the next
 * one. Touching intervals do not.
 */
fun Weekly.overlapping(): Set<Int> {
    fun Interval.minutes(): IntRange {
        val start = start.hour * 60 + start.minute
        val end = end.hour * 60 + end.minute
        return start until if (end > start) end else end + MINUTES_PER_DAY
    }
    fun IntRange.meets(other: IntRange) = listOf(-MINUTES_PER_DAY, 0, MINUTES_PER_DAY).any { shift -> first < other.last + shift + 1 && other.first + shift < last + 1 }
    return intervals.indices.filter { i -> intervals.indices.any { j -> j != i && intervals[i].minutes().meets(intervals[j].minutes()) } }.toSet()
}
