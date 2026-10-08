package io.github.lechaosx.padla.ui

import android.content.Context
import android.content.res.Configuration
import io.github.lechaosx.padla.Interval
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import java.util.TimeZone
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35])
class RangeTest {
    private val zone = TimeZone.getDefault()

    @After
    fun restoreZone() = TimeZone.setDefault(zone)

    /** The app's context in [language], with the 12-hour clock of the US for English and the 24-hour one for Czech. */
    private fun context(language: String): Context {
        val locale = Locale.forLanguageTag(if (language == "cs") "cs-CZ" else "en-US")
        Locale.setDefault(locale)
        val configuration = Configuration(RuntimeEnvironment.getApplication().resources.configuration).apply { setLocale(locale) }
        return RuntimeEnvironment.getApplication().createConfigurationContext(configuration)
    }

    private val en get() = context("en")
    private val cs get() = context("cs")

    /** The range with the spaces that keep times and dates together as plain ones. */
    private fun Range.plain() = copy(start = start.replace(' ', ' ').replace(' ', ' '), end = end.replace(' ', ' ').replace(' ', ' '))

    private fun interval(start: String, end: String) = Interval(LocalTime.parse(start), LocalTime.parse(end))

    @Test
    fun `a length reads in hours and minutes, in days beyond a day, and in words for TalkBack`() {
        assertEquals(Length("30 min", "30 minutes"), en.length(30))
        assertEquals(Length("4 h 30 min", "4 hours, 30 minutes"), en.length(270))
        assertEquals(Length("24 h", "24 hours"), en.length(24 * 60))
        assertEquals(Length("1 d 2 h", "1 day, 2 hours"), en.length(26 * 60))
        assertEquals(Length("4 h 30 min", "4 hodiny a\u00a030 minut"), cs.length(270))
    }

    @Test
    fun `an interval's pills carry their own AM or PM, and one past midnight shows by its length`() {
        assertEquals(Range("8:00 AM", "12:30 PM", en.length(270)), en.intervalRange(interval("08:00", "12:30")).plain())
        assertEquals(Range("10:00 PM", "2:00 AM", en.length(240)), en.intervalRange(interval("22:00", "02:00")).plain())
        assertEquals(Range("22:00", "2:00", cs.length(240)), cs.intervalRange(interval("22:00", "02:00")).plain())
    }

    @Test
    fun `an interval that ends at its start lasts a whole day`() {
        assertEquals(Range("9:00 AM", "9:00 AM", en.length(24 * 60)), en.intervalRange(interval("09:00", "09:00")).plain())
    }

    @Test
    fun `an interval that ends at midnight ends at the end of the day`() {
        assertEquals(Range("17:00", "24:00", cs.length(7 * 60)), cs.intervalRange(interval("17:00", "00:00")).plain())
        assertEquals(Range("5:00 PM", "Midnight", en.length(7 * 60)), en.intervalRange(interval("17:00", "00:00")).plain())
    }

    @Test
    fun `a span across the night that daylight saving time ends lasts as long as it really does`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Prague"))
        val saturday = LocalDateTime.of(2026, 10, 24, 22, 0)
        assertEquals(en.length(9 * 60), en.spanLength(saturday, saturday.plusHours(8)))
    }

    @Test
    fun `a span of whole days lasts days, and one that ends before it starts has no length`() {
        val monday = LocalDateTime.of(2026, 10, 12, 0, 0)
        assertEquals(Length("5 d", "5 days"), en.spanLength(monday, monday.plusDays(5)))
        assertEquals(null, en.spanLength(monday, monday))
        assertEquals(null, en.spanLength(monday, monday.minusHours(1)))
    }
}
