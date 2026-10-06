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

/** A weekday and time that reads mid-sentence, so the day name keeps its locale's casing. */
fun Context.moment(time: LocalDateTime): String {
    val locale = resources.configuration.locales[0]
    return getString(
        R.string.moment,
        time.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
        // A line never breaks between the time and its AM or PM.
        timeFormat(locale, DateFormat.is24HourFormat(this)).format(time).replace(' ', '\u00A0').replace('\u202F', '\u00A0'),
    )
}
