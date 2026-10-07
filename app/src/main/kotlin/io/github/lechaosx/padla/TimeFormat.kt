package io.github.lechaosx.padla

import android.content.Context
import android.text.format.DateFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Formats times by the phone's 24-hour setting, after the [date] skeleton fields if any. */
fun timeFormat(locale: Locale, is24Hour: Boolean, date: String = ""): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, date + if (is24Hour) "Hm" else "hm"), locale)

/**
 * [time] as briefly as it reads unambiguously at [now]: the time alone on the current day, after its weekday within a
 * week either way, and with its date beyond that. It reads mid-sentence, so a weekday keeps its locale's casing.
 */
fun Context.moment(time: LocalDateTime, now: LocalDateTime): String {
    val locale = resources.configuration.locales[0]
    val is24Hour = DateFormat.is24HourFormat(this)
    // A line never breaks within a time or a date.
    fun DateTimeFormatter.unbroken() = format(time).replace(' ', '\u00A0').replace('\u202F', '\u00A0')
    val clock = timeFormat(locale, is24Hour).unbroken()
    return when {
        time.toLocalDate() == now.toLocalDate() -> clock
        time.toLocalDate() in now.toLocalDate().minusDays(6)..now.toLocalDate().plusDays(6) -> getString(R.string.moment, time.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), clock)
        else -> timeFormat(locale, is24Hour, "MMMd").unbroken()
    }
}
