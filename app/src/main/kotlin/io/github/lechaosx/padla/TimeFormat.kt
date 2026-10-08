package io.github.lechaosx.padla

import android.content.Context
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Formats times by the phone's 24-hour setting, after the [date] skeleton fields if any, and without AM or PM unless
 * [marker]. With [midnight], a time at midnight reads as the end of its day: 24:00, or [midnight] on a 12-hour clock,
 * where 12:00 AM reads as the start of the day.
 */
fun timeFormat(locale: Locale, is24Hour: Boolean, date: String = "", marker: Boolean = true, midnight: String? = null): DateTimeFormatter {
    val pattern = DateFormat.getBestDateTimePattern(locale, date + if (is24Hour) "Hm" else "hm")
    return DateTimeFormatter.ofPattern(
        when {
            midnight == null -> if (marker) pattern else pattern.replace(Regex("\\s*a+\\s*"), " ").trim()
            // k counts a day's hours from 1 to 24, so midnight is the 24:00 of the day before.
            is24Hour -> pattern.replace('H', 'k')
            else -> pattern.replace(Regex("(a+[\\s\u00A0\u202F]*)?[hK]+\\W*m+([\\s\u00A0\u202F]*a+)?"), "'$midnight'")
        },
        locale,
    )
}

/** The text with its spaces made non-breaking, so that a line never breaks within it, such as within a time or a date. */
fun String.unbroken() = replace(' ', ' ').replace(' ', ' ')

/** The last day that a span ending at [end] covers: the day before for an end at midnight, which reads as that day's end. */
fun closingDay(end: LocalDateTime): LocalDate = (if (end.toLocalTime() == LocalTime.MIDNIGHT) end.minusDays(1) else end).toLocalDate()

/**
 * [time] by the phone's clock, without AM or PM unless [marker]. As an [end], midnight is the end of the day before,
 * worded for a sentence or, while [alone], on its own.
 */
fun Context.clock(time: LocalTime, end: Boolean = false, marker: Boolean = true, alone: Boolean = false): String {
    val midnight = getString(if (alone) R.string.midnight_alone else R.string.midnight).takeIf { end && time == LocalTime.MIDNIGHT }
    return timeFormat(resources.configuration.locales[0], DateFormat.is24HourFormat(this), marker = marker, midnight = midnight).format(time)
}

/**
 * [time] as briefly as it reads unambiguously at [now]: the time alone on the current day, after its weekday within a
 * week either way, and with its date beyond that. It reads mid-sentence, so a weekday keeps its locale's casing. Without
 * [marker], a 12-hour time leaves out its AM or PM. As an [end], midnight reads as the end of the day before.
 */
fun Context.moment(time: LocalDateTime, now: LocalDateTime, marker: Boolean = true, end: Boolean = false): String {
    val locale = resources.configuration.locales[0]
    val is24Hour = DateFormat.is24HourFormat(this)
    val midnight = getString(R.string.midnight).takeIf { end && time.toLocalTime() == LocalTime.MIDNIGHT }
    // The day before at midnight, which the format writes as that day's end.
    val shown = if (midnight != null) time.minusDays(1) else time
    val clock = timeFormat(locale, is24Hour, marker = marker, midnight = midnight).format(shown).unbroken()
    return when {
        shown.toLocalDate() == now.toLocalDate() -> clock
        shown.toLocalDate() in now.toLocalDate().minusDays(6)..now.toLocalDate().plusDays(6) -> getString(R.string.moment, shown.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), clock)
        else -> timeFormat(locale, is24Hour, "MMMd", marker, midnight).format(shown).unbroken()
    }
}

/**
 * [date] as a day at [now]: its weekday and day of the month within four weeks, where the day of the month is
 * unambiguous, and with its month beyond that.
 */
fun Context.day(date: LocalDate, now: LocalDateTime): String {
    val locale = resources.configuration.locales[0]
    fun format(skeleton: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(date)
    return if (date in now.toLocalDate().minusDays(6)..now.toLocalDate().plusDays(27)) {
        "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} ${format("d")}".unbroken()
    } else {
        format("MMMEd").unbroken()
    }
}

/**
 * From [from] until [until] as briefly as it reads at [now]: a span that runs by its end while [byEnd], and a span
 * within one day with its day and a shared AM or PM once. Its end at midnight reads as the end of the day before.
 * Without an end, it is since or from its start.
 */
fun Context.timeSpan(from: LocalDateTime, until: LocalDateTime?, now: LocalDateTime, byEnd: Boolean = true): String {
    if (until == null) return getString(if (from <= now) R.string.span_since else R.string.span_from, moment(from, now))
    if (byEnd && from <= now) return getString(R.string.status_until, moment(until, now, end = true))
    if (from.toLocalDate() != closingDay(until)) return getString(R.string.span, moment(from, now), moment(until, now, end = true))
    // Midnight as an end has no AM or PM to share.
    val shared = until.toLocalTime() != LocalTime.MIDNIGHT && (from.hour < 12) == (until.hour < 12)
    return getString(R.string.span, moment(from, now, marker = !shared), clock(until.toLocalTime(), end = true).unbroken())
}
