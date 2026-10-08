package io.github.lechaosx.padla

import android.content.res.Configuration
import android.provider.Settings
import io.github.lechaosx.padla.ui.localTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale
import java.util.TimeZone
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "en-rUS")
class TimeFormatTest {
    private val context = RuntimeEnvironment.getApplication()
    private val zone = TimeZone.getDefault()
    private val tuesdayMorning = LocalDateTime.of(2026, 10, 6, 9, 0)

    private fun clock(hours: String) = Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, hours)

    @After
    fun restoreZone() = TimeZone.setDefault(zone)

    @Test
    fun `a moment on the current day omits its day`() {
        clock("24")
        assertEquals("20:00", context.moment(tuesdayMorning.withHour(20), tuesdayMorning))
    }

    @Test
    fun `a moment on another day names its weekday`() {
        clock("24")
        assertEquals("Wed 20:00", context.moment(tuesdayMorning.plusDays(1).withHour(20), tuesdayMorning))
        assertEquals("Mon 20:00", context.moment(tuesdayMorning.minusDays(1).withHour(20), tuesdayMorning))
    }

    @Test
    fun `a moment a week or more ahead names its date, as its weekday would name a nearer day`() {
        clock("24")
        assertEquals("Mon 20:00", context.moment(tuesdayMorning.plusDays(6).withHour(20), tuesdayMorning))
        assertEquals("Oct\u00A013,\u00A020:00", context.moment(tuesdayMorning.plusDays(7).withHour(20), tuesdayMorning))
    }

    @Test
    fun `the day changes at midnight`() {
        clock("24")
        val midnight = LocalDateTime.of(2026, 10, 7, 0, 0)
        assertEquals("Wed 00:00", context.moment(midnight, midnight.minusMinutes(1)))
        assertEquals("23:59", context.moment(midnight.plusDays(1).minusMinutes(1), midnight))
    }

    @Test
    fun `a moment follows the phone's 12-hour clock without breaking before its AM or PM`() {
        clock("12")
        assertEquals("8:00\u00A0PM", context.moment(tuesdayMorning.withHour(20), tuesdayMorning))
        assertEquals("Wed 8:00\u00A0PM", context.moment(tuesdayMorning.plusDays(1).withHour(20), tuesdayMorning))
    }

    @Test
    fun `an end at midnight reads as the 24th hour of the day it closes, and a start at midnight as its first`() {
        clock("24")
        val wednesday = LocalDateTime.of(2026, 10, 7, 0, 0)
        assertEquals("24:00", context.moment(wednesday, tuesdayMorning, end = true))
        assertEquals("Wed 24:00", context.moment(wednesday.plusDays(1), tuesdayMorning, end = true))
        assertEquals("Oct\u00A016,\u00A024:00", context.moment(wednesday.plusDays(10), tuesdayMorning, end = true))
        assertEquals("Wed 00:00", context.moment(wednesday, tuesdayMorning))
    }

    @Test
    fun `an end at midnight on a 12-hour clock reads as midnight of the day it closes`() {
        clock("12")
        val wednesday = LocalDateTime.of(2026, 10, 7, 0, 0)
        assertEquals("midnight", context.moment(wednesday, tuesdayMorning, end = true))
        assertEquals("Wed midnight", context.moment(wednesday.plusDays(1), tuesdayMorning, end = true))
        assertEquals("Oct\u00A016,\u00A0midnight", context.moment(wednesday.plusDays(10), tuesdayMorning, end = true))
        assertEquals("Wed 12:00\u00A0AM", context.moment(wednesday, tuesdayMorning))
    }

    @Test
    fun `in Czech, a sentence runs until midnight in its genitive, and a chip shows midnight alone`() {
        clock("12")
        val cs = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("cs-CZ")) })
        assertEquals("půlnoci", cs.moment(LocalDateTime.of(2026, 10, 7, 0, 0), tuesdayMorning, end = true))
        assertEquals("půlnoc", cs.clock(LocalTime.MIDNIGHT, end = true, alone = true))
    }

    @Test
    fun `a span that ends at midnight ends on the day it closes`() {
        clock("24")
        val monday = LocalDateTime.of(2026, 10, 12, 0, 0)
        assertEquals("Mon 00:00 – Oct\u00A016,\u00A024:00", context.timeSpan(monday, monday.plusDays(5), tuesdayMorning))
        assertEquals("Wed 18:00 – 24:00", context.timeSpan(monday.minusDays(5).withHour(18), monday.minusDays(4), tuesdayMorning))
        assertEquals("Until 24:00", context.timeSpan(tuesdayMorning.minusHours(1), tuesdayMorning.plusDays(1).toLocalDate().atStartOfDay(), tuesdayMorning))
        clock("12")
        assertEquals("Wed 9:00\u00A0AM – midnight", context.timeSpan(monday.minusDays(5).withHour(9), monday.minusDays(4), tuesdayMorning))
    }

    @Test
    fun `a span within one day names its day once, and its AM or PM once when both share it`() {
        clock("12")
        val thursday = LocalDateTime.of(2026, 10, 8, 13, 0)
        assertEquals("Thu 1:00 – 2:00\u00A0PM", context.timeSpan(thursday, thursday.plusHours(1), tuesdayMorning))
        assertEquals("Thu 11:00\u00A0AM – 2:00\u00A0PM", context.timeSpan(thursday.minusHours(2), thursday.plusHours(1), tuesdayMorning))
        clock("24")
        assertEquals("Thu 13:00 – 14:00", context.timeSpan(thursday, thursday.plusHours(1), tuesdayMorning))
    }

    @Test
    fun `a span across days names both days, and a running one only its end`() {
        clock("24")
        val wednesday = LocalDateTime.of(2026, 10, 7, 18, 0)
        assertEquals("Wed 18:00 – Thu 08:00", context.timeSpan(wednesday, wednesday.plusHours(14), tuesdayMorning))
        assertEquals("Until 12:00", context.timeSpan(tuesdayMorning.minusHours(1), tuesdayMorning.withHour(12), tuesdayMorning))
    }

    @Test
    fun `a rejected call's day is the day in the phone's time zone`() {
        clock("24")
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Prague"))
        // Tuesday in UTC, but half past midnight on Wednesday in Prague.
        val call = ZonedDateTime.of(2026, 10, 6, 22, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val wednesdayMorning = LocalDateTime.of(2026, 10, 7, 8, 0)

        assertEquals("00:30", context.moment(localTime(call), wednesdayMorning))
        assertEquals("Wed 00:30", context.moment(localTime(call), tuesdayMorning.withHour(23)))
    }
}
