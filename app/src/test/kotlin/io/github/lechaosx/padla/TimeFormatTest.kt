package io.github.lechaosx.padla

import android.provider.Settings
import io.github.lechaosx.padla.ui.localTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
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
