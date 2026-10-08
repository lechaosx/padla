package io.github.lechaosx.padla

import android.content.Context
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Formats times by the phone's 24-hour setting, after the [date] skeleton fields if any, and without AM or PM unless [marker]. */
fun timeFormat(locale: Locale, is24Hour: Boolean, date: String = "", marker: Boolean = true): DateTimeFormatter {
    val pattern = DateFormat.getBestDateTimePattern(locale, date + if (is24Hour) "Hm" else "hm")
    return DateTimeFormatter.ofPattern(if (marker) pattern else pattern.replace(Regex("\\s*a+\\s*"), " ").trim(), locale)
}

/** The text with its spaces made non-breaking, so that a line never breaks within it, such as within a time or a date. */
fun String.unbroken() = replace(' ', ' ').replace(' ', ' ')

/**
 * [time] as briefly as it reads unambiguously at [now]: the time alone on the current day, after its weekday within a
 * week either way, and with its date beyond that. It reads mid-sentence, so a weekday keeps its locale's casing. Without
 * [marker], a 12-hour time leaves out its AM or PM.
 */
fun Context.moment(time: LocalDateTime, now: LocalDateTime, marker: Boolean = true): String {
    val locale = resources.configuration.locales[0]
    val is24Hour = DateFormat.is24HourFormat(this)
    val clock = timeFormat(locale, is24Hour, marker = marker).format(time).unbroken()
    return when {
        time.toLocalDate() == now.toLocalDate() -> clock
        time.toLocalDate() in now.toLocalDate().minusDays(6)..now.toLocalDate().plusDays(6) -> getString(R.string.moment, time.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), clock)
        else -> timeFormat(locale, is24Hour, "MMMd", marker).format(time).unbroken()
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

/** Whether a span from [from] until [until] is made of whole days. */
fun wholeDays(from: LocalDateTime, until: LocalDateTime) = from.toLocalTime() == LocalTime.MIDNIGHT && until.toLocalTime() == LocalTime.MIDNIGHT

/**
 * From [from] until [until] as briefly as it reads at [now]: whole days by their first and last day, a span that runs
 * by its end while [byEnd], and a span within one day with its day and a shared AM or PM once. Without an end, it is
 * since or from its start.
 */
fun Context.timeSpan(from: LocalDateTime, until: LocalDateTime?, now: LocalDateTime, byEnd: Boolean = true): String {
    if (until == null) return getString(if (from <= now) R.string.span_since else R.string.span_from, moment(from, now))
    if (wholeDays(from, until)) {
        val last = until.toLocalDate().minusDays(1)
        return if (last == from.toLocalDate()) day(last, now) else getString(R.string.span, day(from.toLocalDate(), now), day(last, now))
    }
    if (byEnd && from <= now) return getString(R.string.status_until, moment(until, now))
    if (from.toLocalDate() != until.toLocalDate()) return getString(R.string.span, moment(from, now), moment(until, now))
    val shared = (from.hour < 12) == (until.hour < 12)
    return getString(R.string.span, moment(from, now, marker = !shared), moment(until, until))
}
