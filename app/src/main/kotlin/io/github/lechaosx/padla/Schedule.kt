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

@Serializable
data class Shift(
    @Serializable(with = MinuteOfDaySerializer::class) val start: LocalTime,
    @Serializable(with = MinuteOfDaySerializer::class) val end: LocalTime,
)

/** A weekly schedule in local wall-clock time, with at most one shift per day. */
@Serializable
data class Schedule(val shifts: Map<DayOfWeek, Shift>) {
    fun isWorkingAt(time: LocalDateTime): Boolean =
        listOf(time.toLocalDate().minusDays(1), time.toLocalDate()).any { date ->
            span(date)?.let { (start, end) -> time >= start && time < end } == true
        }

    /** The first moment after [time] at which [isWorkingAt] changes, or null if it never does. */
    fun nextTransitionAfter(time: LocalDateTime): LocalDateTime? {
        val working = isWorkingAt(time)
        // The schedule repeats weekly, so any change happens within the spans of these days.
        return (-1L..7L).mapNotNull { span(time.toLocalDate().plusDays(it)) }
            .flatMap { it.toList() }
            .filter { it > time }
            .sorted()
            .firstOrNull { isWorkingAt(it) != working }
    }

    /** The shift starting on [date]; one that ends at or before its start ends on the next day. */
    private fun span(date: LocalDate): Pair<LocalDateTime, LocalDateTime>? = shifts[date.dayOfWeek]?.let { shift ->
        val endDate = if (shift.end > shift.start) date else date.plusDays(1)
        date.atTime(shift.start) to endDate.atTime(shift.end)
    }

    companion object {
        val DEFAULT = Schedule(
            listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
                .associateWith { Shift(LocalTime.of(9, 0), LocalTime.of(17, 0)) },
        )
    }
}
