package io.github.lechaosx.padla.ui

import android.content.Context
import android.content.res.Configuration
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.NINE_TO_FIVE
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_MORNING
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35])
class OutcomeTest {
    private val now = TUESDAY_MORNING
    private val week = HourRule(NINE_TO_FIVE, id = 1)

    /** The app's context in [language], with the 12-hour clock of the US for English and the 24-hour one for Czech. */
    private fun context(language: String): Context {
        val locale = Locale.forLanguageTag(if (language == "cs") "cs-CZ" else "en-US")
        Locale.setDefault(locale)
        val configuration = Configuration(RuntimeEnvironment.getApplication().resources.configuration).apply { setLocale(locale) }
        return RuntimeEnvironment.getApplication().createConfigurationContext(configuration)
    }

    private fun exception(from: Int, until: Int?, available: Boolean) =
        HourRule(Once(now.withHour(from).withMinute(0), until?.let { now.withHour(it).withMinute(0) }, available), id = 2)

    /** The outcome with the spaces that keep times and dates together as plain ones. */
    private fun Outcome.plain() = copy(text = text.replace('\u00a0', ' ').replace('\u202f', ' '))

    private fun outcome(language: String, rules: List<HourRule>, index: Int = 0) = context(language).hourOutcome(Config(hours = rules), index, now).plain()

    @Test
    fun `an exception says what work calls do and when`() {
        assertEquals(Outcome("Work calls are rejected 11:00 AM – 12:00 PM.", warning = false), outcome("en", listOf(exception(11, 12, false), week)))
        assertEquals(Outcome("Pracovní hovory se odmítají 11:00 – 12:00.", warning = false), outcome("cs", listOf(exception(11, 12, false), week)))
        assertEquals(Outcome("Work calls ring from 6:00 PM until you switch back.", warning = false), outcome("en", listOf(exception(18, null, true), week)))
    }

    @Test
    fun `a span of whole days says its moments, ending at the end of its last day`() {
        val monday = now.plusDays(6).withHour(0).withMinute(0)
        val vacation = HourRule(Once(monday, monday.plusDays(5), false), id = 2)
        assertEquals(Outcome("Pracovní hovory se odmítají po 0:00 – 16. 10. 24:00.", warning = false), outcome("cs", listOf(vacation, week)))
        val rule = CallerRule(Callers.Contacts, CallerKind.PERSONAL, from = monday, until = monday.plusDays(5), id = 1)
        assertEquals(Outcome("Všechny kontakty – osobní: zvoní vždy. Po 0:00 – 16. 10. 24:00.", warning = false), context("cs").callerOutcome("Všechny kontakty", rule, problem = null, now).plain())
    }

    @Test
    fun `an exception that changes nothing says so with its time`() {
        assertEquals(
            Outcome("Changes nothing: work calls already ring 11:00 AM – 12:00 PM.", warning = true),
            outcome("en", listOf(exception(11, 12, true), week)),
        )
        assertEquals(
            Outcome("Nic nemění: pracovní hovory zvoní už tak 11:00 – 12:00.", warning = true),
            outcome("cs", listOf(exception(11, 12, true), week)),
        )
    }

    @Test
    fun `an exception whose end is not after its start or now asks for one`() {
        assertEquals(
            Outcome("The end must come after the start and after now.", warning = true),
            outcome("en", listOf(exception(11, 11, false), week)),
        )
    }

    @Test
    fun `working days say when work calls ring, and what keeps them from being saved`() {
        val lunch = Weekly(NINE_TO_FIVE.days, listOf(Interval(LocalTime.of(8, 0), LocalTime.of(12, 0)), Interval(LocalTime.of(12, 30), LocalTime.of(16, 30))))
        assertEquals(Outcome("Weekdays: work calls ring 8:00 AM – 12:00 PM, 12:30 PM – 4:30 PM.", warning = false), outcome("en", listOf(HourRule(lunch, 1))))
        assertEquals(Outcome("Všední dny: pracovní hovory zvoní 8:00 – 12:00, 12:30 – 16:30.", warning = false), outcome("cs", listOf(HourRule(lunch, 1))))
        assertEquals(Outcome("Choose at least one day.", warning = true), outcome("en", listOf(HourRule(lunch.copy(days = emptySet()), 1))))
        val overlap = lunch.copy(intervals = listOf(Interval(LocalTime.of(8, 0), LocalTime.of(12, 0)), Interval(LocalTime.of(11, 0), LocalTime.of(13, 0))))
        assertEquals(Outcome("Some hours overlap.", warning = true), outcome("en", listOf(HourRule(overlap, 1))))
        val saturday = HourRule(Weekly(setOf(DayOfWeek.SATURDAY), listOf(Interval(LocalTime.of(10, 0), LocalTime.of(11, 0)))), 2)
        assertEquals(
            Outcome("Changes nothing: work calls already ring Sat 10:00 AM – 11:00 AM.", warning = true),
            outcome("en", listOf(HourRule(Weekly(setOf(DayOfWeek.SATURDAY), listOf(Interval(LocalTime.of(9, 0), LocalTime.of(12, 0)))), 1), saturday), index = 1),
        )
    }

    @Test
    fun `a caller rule says who the callers are and what that means`() {
        val jana = CallerRule(Callers.Contact("jana", "Jana Nováková"), CallerKind.PERSONAL, id = 1)
        assertEquals(Outcome("Jana Nováková is personal: always rings.", warning = false), context("en").callerOutcome("Jana Nováková", jana, problem = null, now).plain())
        assertEquals(Outcome("Jana Nováková – osobní: zvoní vždy.", warning = false), context("cs").callerOutcome("Jana Nováková", jana, problem = null, now).plain())
        assertEquals(
            Outcome("Never reached: rule 1, Jana, matches these callers first.", warning = true),
            context("en").callerOutcome("Jana Nováková", jana, problem = "Never reached: rule 1, Jana, matches these callers first.", now).plain(),
        )
        val tonight = jana.copy(until = now.withHour(21).withMinute(0))
        assertEquals(Outcome("Jana Nováková is personal: always rings. Until 9:00 PM.", warning = false), context("en").callerOutcome("Jana Nováková", tonight, problem = null, now).plain())
    }
}
