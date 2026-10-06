package io.github.lechaosx.padla

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Duration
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

const val MINUTES_PER_DAY = 24 * 60

@Serializable
data class Interval(
    @Serializable(with = MinuteOfDaySerializer::class) val start: LocalTime,
    @Serializable(with = MinuteOfDaySerializer::class) val end: LocalTime,
)

/** The [intervals] worked on each of [days]. */
@Serializable
data class Block(val days: Set<DayOfWeek>, val intervals: List<Interval>)

/** A weekly schedule in local wall-clock time, worked whenever an interval of any block covers the moment. */
@Serializable
data class Schedule(val blocks: List<Block>) {
    fun isWorkingAt(time: LocalDateTime): Boolean =
        listOf(time.toLocalDate().minusDays(1), time.toLocalDate()).any { date ->
            spans(date).any { (start, end) -> time >= start && time < end }
        }

    /** The first moment after [time] at which [isWorkingAt] changes, or null if it never does. */
    fun nextTransitionAfter(time: LocalDateTime): LocalDateTime? {
        val working = isWorkingAt(time)
        // The schedule repeats weekly, so any change happens within the spans of these days.
        return (-1L..7L).flatMap { spans(time.toLocalDate().plusDays(it)) }
            .flatMap { it.toList() }
            .filter { it > time }
            .sorted()
            .firstOrNull { isWorkingAt(it) != working }
    }

    /** The worked parts of [date] in minutes from its midnight, sorted and merged; each end is exclusive and at most 1440. */
    fun workedMinutes(date: LocalDate): List<Pair<Int, Int>> {
        val midnight = date.atStartOfDay()
        fun minute(time: LocalDateTime) = Duration.between(midnight, time).toMinutes().coerceIn(0, MINUTES_PER_DAY.toLong()).toInt()
        return listOf(date.minusDays(1), date).flatMap(::spans)
            .map { (start, end) -> minute(start) to minute(end) }
            .filter { (start, end) -> start < end }
            .sortedBy { it.first }
            .fold(emptyList()) { merged, span ->
                val last = merged.lastOrNull()
                if (last != null && span.first <= last.second) merged.dropLast(1) + (last.first to maxOf(last.second, span.second)) else merged + span
            }
    }

    /** The intervals starting on [date]; one that ends at or before its start ends on the next day. */
    private fun spans(date: LocalDate): List<Pair<LocalDateTime, LocalDateTime>> =
        blocks.filter { date.dayOfWeek in it.days }.flatMap { it.intervals }.map { interval ->
            val endDate = if (interval.end > interval.start) date else date.plusDays(1)
            date.atTime(interval.start) to endDate.atTime(interval.end)
        }

    companion object {
        val DEFAULT = Schedule(
            listOf(
                Block(
                    setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                    listOf(Interval(LocalTime.of(9, 0), LocalTime.of(17, 0))),
                ),
            ),
        )
    }
}
