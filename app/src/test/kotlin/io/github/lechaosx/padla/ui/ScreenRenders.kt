package io.github.lechaosx.padla.ui

import android.telephony.TelephonyManager.CALL_STATE_IDLE
import android.telephony.TelephonyManager.CALL_STATE_RINGING
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.lechaosx.padla.Availability
import io.github.lechaosx.padla.Block
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Decision
import io.github.lechaosx.padla.Detection
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.Mode
import io.github.lechaosx.padla.NumberRule
import io.github.lechaosx.padla.Override
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Schedule
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.Sim
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone
import org.robolectric.annotation.Config as Robolectric

/** Renders the screens to build/outputs/roborazzi for looking at; run with -Prender. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class ScreenRenders(private val variant: String) {
    @get:org.junit.Rule
    val compose = createComposeRule()

    /** Renders a phone screen, or with [full] one tall enough to show a whole scrolling screen. */
    private fun render(name: String, full: Boolean = false, content: @Composable () -> Unit) {
        val (language, theme, scale) = variant.split('-')
        val region = if (language == "cs") "CZ" else "US"
        Locale.setDefault(Locale.forLanguageTag("$language-$region"))
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Prague"))
        RuntimeEnvironment.setQualifiers("+$language-r$region-$theme")
        if (full) RuntimeEnvironment.setQualifiers("+h2200dp")
        RuntimeEnvironment.setFontScale(scale.toFloat())
        compose.setContent { PadlaTheme(content) }
        compose.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/$variant/$name.png")
    }

    private fun home(name: String, config: Config, now: LocalDateTime, setup: Setup = SETUP) = render("home-$name") {
        HomeScreen(config, CALLS, setup, now, false, {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun homeWork() = home("1-prace", CONFIG, TUESDAY_MORNING)

    @Test fun homeBreak() = home("2-pauzicka", CONFIG.copy(override = Override(Duty.BREAK, TUESDAY_MORNING.with(LocalTime.of(12, 0)))), TUESDAY_MORNING)

    @Test fun homeOff() = home("3-padla", CONFIG, TUESDAY_EVENING)

    @Test fun homeOvertime() =
        home("4-prescas", CONFIG.copy(override = Override(Duty.OVERTIME, TUESDAY_EVENING.plusDays(1).with(LocalTime.of(8, 0)))), TUESDAY_EVENING)

    @Test fun homeInactive() = home("5-inactive", CONFIG.copy(enabled = false), TUESDAY_EVENING)

    @Test fun homeSetup() =
        home("6-setup", CONFIG.copy(enabled = false, workSubId = null), TUESDAY_EVENING, SETUP.copy(screening = false, notifications = false))

    @Test fun homeSetupOneSim() =
        home("7-setup-one-sim", CONFIG.copy(enabled = false, workSubId = null), TUESDAY_EVENING, SETUP.copy(screening = false, notifications = false, sims = SETUP.sims.take(1)))

    @Test fun hours() = render("hours") { HoursScreen(stringResource(R.string.hours_title), null, CONFIG.hours, {}, {}) }

    @Test fun hoursFull() = render("hours-full", full = true) { HoursScreen(stringResource(R.string.hours_title), null, CONFIG.hours, {}, {}) }

    @Test fun homeFull() = render("home-full", full = true) {
        HomeScreen(CONFIG, CALLS, SETUP, TUESDAY_MORNING, false, {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun exceptions() = render("exceptions") { ExceptionsScreen(CONFIG, {}, {}, {}, {}) }

    @Test fun rule() = render("rule") { RuleScreen(CONFIG, Rule.Unknown, {}, {}, {}) }

    @Test fun ruleRejected() = render("rule-rejected") { RuleScreen(CONFIG, Rule.Number(2), {}, {}, {}) }

    @Test fun timePicker() = render("time-picker") {
        HoursScreen(stringResource(R.string.hours_title), null, CONFIG.hours, {}, {})
        TimeDialog(stringResource(R.string.interval_start), LocalTime.of(12, 30), {}, {})
    }

    @Test fun calls() = render("calls") { CallsScreen(CALLS, SETUP.sims, {}) }

    @Test fun icons() = render("icons") {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                listOf(CircleShape, RoundedCornerShape(28.dp)).forEach { shape ->
                    Box(Modifier.size(108.dp).clip(shape).background(colorResource(R.color.ic_launcher_background))) {
                        Icon(painterResource(R.drawable.ic_launcher_foreground), null, tint = Color.Unspecified, modifier = Modifier.size(108.dp))
                    }
                }
                Box(Modifier.size(108.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)) {
                    Icon(painterResource(R.drawable.ic_launcher_foreground), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(108.dp))
                }
            }
            listOf(24.dp, 18.dp, 48.dp).forEach { size ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(R.drawable.ic_ringing, R.drawable.ic_rejecting).forEach {
                        Box(Modifier.background(Color.Black).padding(6.dp)) { Icon(painterResource(it), null, tint = Color.White, modifier = Modifier.size(size)) }
                        Box(Modifier.background(Color.White).padding(6.dp)) { Icon(painterResource(it), null, tint = Color.Black, modifier = Modifier.size(size)) }
                    }
                    Text("$size", color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants() = listOf("en-notnight-1", "en-night-1", "en-notnight-1.3", "cs-notnight-1", "cs-night-1", "cs-notnight-1.3")

        private val WEEKDAYS = setOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY)
        private fun interval(start: Int, startMinute: Int, end: Int, endMinute: Int) = Interval(LocalTime.of(start, startMinute), LocalTime.of(end, endMinute))

        val CONFIG = Config(
            workSubId = 2,
            enabled = true,
            hours = Schedule(
                listOf(
                    Block(WEEKDAYS, listOf(interval(8, 0, 12, 0), interval(12, 30, 16, 30))),
                    Block(setOf(FRIDAY), listOf(interval(8, 0, 13, 0))),
                    Block(setOf(SUNDAY), listOf(interval(22, 0, 2, 0))),
                ),
            ),
            unknownNumbers = Availability(Mode.OWN_HOURS, Schedule(listOf(Block(WEEKDAYS + FRIDAY, listOf(interval(9, 0, 15, 0)))))),
            numbers = listOf(
                NumberRule("+420 777 123 456", "Jana Nováková", Availability(Mode.ALWAYS_ALLOWED)),
                NumberRule("+420 603 555 010", null, Availability(Mode.OWN_HOURS, Schedule(listOf(Block(setOf(SATURDAY), listOf(interval(10, 0, 12, 0))))))),
                NumberRule("+420 800 100 200", "Telemarketing", Availability(Mode.ALWAYS_REJECTED)),
            ),
        )
        val SETUP = Setup(
            screening = true,
            permissions = true,
            notifications = true,
            sims = listOf(Sim(1, "SIM 1 · Vodafone CZ"), Sim(2, "SIM 2 · T-Mobile CZ")),
        )
        val TUESDAY_MORNING: LocalDateTime = LocalDateTime.of(2026, 10, 6, 10, 15)
        val TUESDAY_EVENING: LocalDateTime = LocalDateTime.of(2026, 10, 6, 19, 40)

        private fun call(at: LocalDateTime, number: String, name: String?, decision: Decision) = ScreenedCall(
            at = at.atZone(ZoneId.of("Europe/Prague")).toInstant().toEpochMilli(),
            number = number,
            name = name,
            subId = 2,
            detection = Detection.CALL_STATE,
            callStates = mapOf(1 to CALL_STATE_IDLE, 2 to CALL_STATE_RINGING),
            decision = decision,
        )

        val CALLS = listOf(
            call(TUESDAY_EVENING.minusMinutes(25), "+420 731 222 333", "Petr Dvořák", Decision.OFF_DUTY),
            call(TUESDAY_EVENING.minusHours(1), "+420 777 123 456", "Jana Nováková", Decision.NUMBER_ALWAYS_ALLOWED),
            call(TUESDAY_MORNING.minusMinutes(5), "", null, Decision.UNKNOWN_OUTSIDE_OWN_HOURS),
            call(TUESDAY_MORNING.minusHours(2), "+420 602 987 654", null, Decision.OFF_DUTY),
            call(TUESDAY_MORNING.minusDays(1), "+420 731 222 333", "Petr Dvořák", Decision.WORK),
            call(TUESDAY_MORNING.minusDays(1).minusHours(1), "+420 800 100 200", "Telemarketing", Decision.NUMBER_ALWAYS_REJECTED),
        )
    }
}
