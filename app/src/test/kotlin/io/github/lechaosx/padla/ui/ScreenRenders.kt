package io.github.lechaosx.padla.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.lechaosx.padla.Caller
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.ContactNumber
import io.github.lechaosx.padla.Decision
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.Interval
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.Period
import io.github.lechaosx.padla.Once
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Weekly
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.SimCard
import io.github.lechaosx.padla.SimRole
import io.github.lechaosx.padla.clock
import io.github.lechaosx.padla.day
import io.github.lechaosx.padla.unreachable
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
import java.time.LocalDate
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

    private val resources get() = RuntimeEnvironment.getApplication().resources

    /** Renders a phone screen, or with [full] one tall enough to show a whole scrolling screen, after [act]ing on it. */
    private fun render(name: String, full: Boolean = false, act: () -> Unit = {}, content: @Composable () -> Unit) {
        val (language, theme, scale) = variant.split('-')
        val region = if (language == "cs") "CZ" else "US"
        Locale.setDefault(Locale.forLanguageTag("$language-$region"))
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Prague"))
        RuntimeEnvironment.setQualifiers("+$language-r$region-$theme")
        if (full) RuntimeEnvironment.setQualifiers("+h2200dp")
        RuntimeEnvironment.setFontScale(scale.toFloat())
        compose.setContent { PadlaTheme(content) }
        compose.waitForIdle()
        act()
        compose.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/$variant/$name.png")
    }

    private fun home(
        name: String,
        config: Config,
        now: LocalDateTime,
        setup: Setup = SETUP,
        journal: Journal = journalAt(now),
        full: Boolean = false,
        setUp: Boolean = true,
        deniedForGood: Boolean = false,
        check: suspend (List<CallerRule>) -> RulesCheck = CHECK,
        labels: List<String> = LABELS,
    ) = render("home-$name", full) {
        HomeScreen(config, journal, setup, setUp, now, deniedForGood, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, {}, 0, check, CONTACT_OF, labels)
    }

    @Test fun homeWork() = home("1-prace", CONFIG, TUESDAY_MORNING)

    @Test fun homeBreak() = home("2-pauzicka", CONFIG.withOnce(HourRule(Once(TUESDAY_MORNING, TUESDAY_MORNING.with(LocalTime.of(12, 0)), false), id = 30)), TUESDAY_MORNING)

    @Test fun homeOff() = home("3-padla", CONFIG, TUESDAY_EVENING)

    @Test fun homeOvertime() =
        home("4-prescas", CONFIG.withOnce(HourRule(Once(TUESDAY_EVENING, TUESDAY_EVENING.plusDays(1).with(LocalTime.of(8, 0)), true), id = 30)), TUESDAY_EVENING)

    @Test fun homeOffSwitch() = home("5-switched-off", CONFIG.copy(enabled = false), TUESDAY_EVENING)

    /** First setup from a fresh Padla: call screening, phone access, then a Work or Mixed SIM card. */
    private val fresh = Config()

    @Test fun homeSetupScreening() =
        home("6-setup-1-screening", fresh, TUESDAY_EVENING, SETUP.copy(screening = false, access = false, sims = emptyList()), setUp = false)

    @Test fun homeSetupPhone() =
        home("6-setup-2-phone", fresh, TUESDAY_EVENING, SETUP.copy(access = false, sims = emptyList()), setUp = false)

    @Test fun homeSetupPhoneDenied() =
        home("6-setup-2-phone-denied", fresh, TUESDAY_EVENING, SETUP.copy(access = false, sims = emptyList()), setUp = false, deniedForGood = true)

    @Test fun homeSetupSims() = home("6-setup-3-sims", fresh, TUESDAY_EVENING, setUp = false)

    @Test fun homeSetupSimsOn() = home("6-setup-3-sims-on", fresh.copy(enabled = true), TUESDAY_EVENING, setUp = false)

    @Test fun homeSetupNoSim() = home("6-setup-3-no-sim", fresh, TUESDAY_EVENING, SETUP.copy(sims = emptyList()), setUp = false)

    @Test fun homeScreeningRefused() =
        home("6-setup-1-screening-refused", fresh, TUESDAY_EVENING, SETUP.copy(screening = false, access = false, sims = emptyList()), setUp = false, deniedForGood = true)

    @Test fun homeScreeningLost() = home("7-screening-lost", CONFIG, TUESDAY_EVENING, SETUP.copy(screening = false))

    @Test fun homeScreeningLostOff() = home("7-screening-lost-off", CONFIG.copy(enabled = false), TUESDAY_EVENING, SETUP.copy(screening = false))

    @Test fun homePhoneRevoked() = home("7-phone-revoked", CONFIG, TUESDAY_EVENING, SETUP.copy(access = false, sims = emptyList()))

    @Test fun homeNewSim() =
        home("8-new-sim", CONFIG.copy(sims = listOf(SimCard(1, SimRole.PERSONAL))), TUESDAY_EVENING, SETUP.copy(sims = SETUP.sims.take(1) + NEW_SIM))

    @Test fun homeNothingScreenable() =
        home("8-one-personal", CONFIG.copy(sims = listOf(SimCard(2, SimRole.PERSONAL))), TUESDAY_EVENING, SETUP.copy(sims = SETUP.sims.drop(1)))

    @Test fun homeNoSim() = home("9-no-sim", CONFIG, TUESDAY_EVENING, SETUP.copy(sims = emptyList()))

    @Test fun homeAllPersonal() =
        home("10-all-personal", CONFIG.copy(sims = listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.PERSONAL))), TUESDAY_EVENING)

    @Test fun homeAllPersonalOff() =
        home("10-all-personal-off", CONFIG.copy(enabled = false, sims = listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.PERSONAL))), TUESDAY_EVENING)

    @Composable
    private fun WorkingHours(config: Config = CONFIG, now: LocalDateTime = TUESDAY_MORNING) =
        WorkingHoursScreen(config, now, {}, remember { SnackbarHostState() }, {}, {}, {}, {})

    @Test fun hours() = render("hours") { WorkingHours(HOURS) }

    @Test fun hoursFull() = render("hours-full", full = true) { WorkingHours(HOURS) }

    @Test fun hoursScrolled() = render("hours-scrolled", act = {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(resources.getString(R.string.exception)))
    }) { WorkingHours(HOURS) }

    @Test fun hoursWeek() = render("hours-week", full = true) { WorkingHours() }

    @Test fun hoursNoWorkingDays() = render("hours-no-working-days", full = true) { WorkingHours(HOURS.copy(hours = ONCE.take(2))) }

    @Test fun hoursFirstRun() = render("hours-first-run") { WorkingHours(Config()) }

    @Test fun hoursRevealed() = render("hours-revealed", act = {
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1000)
    }) {
        WorkingHoursScreen(HOURS, TUESDAY_MORNING, {}, remember { SnackbarHostState() }, {}, {}, {}, {}, reveal = HOURS.hours[8].id)
    }

    @Test fun homeFull() = home("full", CONFIG, TUESDAY_MORNING, full = true)

    @Test fun homeNotificationsOff() = render("home-notifications-off", full = true) {
        HomeScreen(CONFIG, journalAt(TUESDAY_MORNING), SETUP, true, TUESDAY_MORNING, false, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, {}, 0, CHECK, CONTACT_OF, notificationsOff = true)
    }

    @Test fun homeCallersMany() = home("17-callers-many", CONFIG.copy(rules = MANY_RULES + SPAN_RULES), TUESDAY_EVENING)

    @Test fun homeNoWorkingDays() = home("15-no-working-days", CONFIG.copy(hours = emptyList()), TUESDAY_MORNING)

    @Test fun homeNoWorkingDaysAllowed() = home("16-no-working-days-allowed", CONFIG.copy(hours = listOf(SWITCHED)), TUESDAY_MORNING)

    @Test fun hoursSwitched() = render("hours-switched", full = true) { WorkingHours(CONFIG.withOnce(SWITCHED.copy(`when` = (SWITCHED.`when` as Once).copy(available = false)))) }

    @Test fun hourSwitched() = render("hour-once-switched") { HourEditor({ it.hourDraft(it.hours[0], TUESDAY_MORNING) }, TUESDAY_MORNING, CONFIG.withOnce(SWITCHED)) }

    @Test fun homeHours() = home("13-hours", HOURS, TUESDAY_MORNING)

    @Test fun homeHoursFull() = home("hours-full", HOURS, TUESDAY_MORNING, full = true)

    @Test fun homeVacation() = home("14-vacation", CONFIG.withOnce(*ONCE.takeLast(2).toTypedArray()), FRIDAY_AFTERNOON, journal = journalAt(TUESDAY_EVENING), full = true)

    @Composable
    private fun HourEditor(draft: (Config) -> HourDraft, now: LocalDateTime, config: Config = HOURS) = HourRuleScreen(config, draft(config), now, {}, {}, {}, {})

    @Test fun hourWeekly() = render("hour-weekly", full = true) { HourEditor({ it.hourDraft(it.hours[7], TUESDAY_MORNING) }, TUESDAY_MORNING) }

    @Test fun hourWeeklyOvernight() = render("hour-weekly-overnight") { HourEditor({ it.hourDraft(it.hours[9], TUESDAY_MORNING) }, TUESDAY_MORNING) }

    @Test fun hourWeeklyOverlap() = render("hour-weekly-overlap", full = true) {
        HourEditor({ it.hourDraft(it.hours[7], TUESDAY_MORNING).let { draft -> draft.copy(rule = draft.rule.copy(`when` = Weekly(emptySet(), listOf(interval(8, 0, 12, 0), interval(11, 0, 16, 30))))) } }, TUESDAY_MORNING)
    }

    @Test fun hourWeeklyNew() = render("hour-weekly-new") { HourEditor({ newWeeklyDraft() }, TUESDAY_MORNING) }

    @Test fun hourWeeklyDiscardNew() = render("hour-weekly-discard-new", act = { compose.onNodeWithContentDescription(resources.getString(R.string.close)).performClick() }) {
        HourEditor({ newWeeklyDraft() }, TUESDAY_MORNING)
    }

    @Test fun hourOnceNewOff() = render("hour-once-new-off") { HourEditor({ it.newOnceDraft(TUESDAY_EVENING) }, TUESDAY_EVENING, CONFIG) }

    @Test fun hourOnceNewOffUnavailable() = render("hour-once-new-off-unavailable") { HourEditor({ it.newOnceDraft(TUESDAY_EVENING, available = false) }, TUESDAY_EVENING, CONFIG) }

    @Test fun hourOnceNewWork() = render("hour-once-new-work", full = true) { HourEditor({ it.newOnceDraft(TUESDAY_MORNING) }, TUESDAY_MORNING, CONFIG) }

    @Test fun hourOnceNewWorkAvailable() = render("hour-once-new-work-available") { HourEditor({ it.newOnceDraft(TUESDAY_MORNING, available = true) }, TUESDAY_MORNING, CONFIG) }

    @Test fun hourOnceInvalid() = render("hour-once-invalid") {
        HourEditor({ it.newOnceDraft(TUESDAY_MORNING).let { draft -> draft.copy(rule = draft.rule.copy(`when` = (draft.rule.`when` as Once).let { once -> once.copy(until = once.from) })) } }, TUESDAY_MORNING, CONFIG)
    }

    @Test fun hoursOwnWarning() = render("hours-own-warning") { OwnHoursScreen("Jana Nováková", CONFIG.rules[2].hours.map { it.copy(days = emptySet()) }, {}, {}) }

    @Test fun hourOnceCovered() = render("hour-once-covered", full = true) { HourEditor({ it.hourDraft(it.hours[3], TUESDAY_MORNING) }, TUESDAY_MORNING) }

    @Test fun hourOnceInside() = render("hour-once-inside", full = true) { HourEditor({ it.hourDraft(it.hours[5], TUESDAY_MORNING) }, TUESDAY_MORNING) }

    @Test fun hourOnceVacation() = render("hour-once-vacation", full = true) { HourEditor({ it.hourDraft(it.hours[6], TUESDAY_MORNING) }, TUESDAY_MORNING) }

    /** Taps the chip that reads [text], which may start with a capital, mid-sentence or not. */
    private fun tapChip(text: String) =
        compose.onNodeWithText(text.replaceFirstChar { it.titlecase(Locale.getDefault()) }).performSemanticsAction(SemanticsActions.OnClick)

    @Test fun hourOnceVacationDate() = render("hour-once-vacation-date", act = {
        tapChip(RuntimeEnvironment.getApplication().day(LocalDate.of(2026, 10, 12), TUESDAY_MORNING))
    }) { HourEditor({ it.hourDraft(it.hours[6], TUESDAY_MORNING) }, TUESDAY_MORNING) }

    @Test fun ruleSpanEndTime() = render("rule-span-end-time", act = {
        tapChip(RuntimeEnvironment.getApplication().clock(LocalTime.of(21, 0), end = true))
    }) { Rule(edit(0, CONFIG.copy(rules = SPAN_RULES + CONFIG.rules)), CONFIG.copy(rules = SPAN_RULES + CONFIG.rules)) }

    @Test fun homeCallsOff() = home("calls-off", CONFIG, TUESDAY_EVENING, full = true)

    @Test fun homeCallsNone() = home("calls-none", CONFIG, TUESDAY_EVENING, journal = JOURNAL.copy(calls = JOURNAL.calls.takeLast(2)), full = true)

    @Test fun homeSimOne() = home("sims-one", CONFIG.copy(sims = CONFIG.sims.take(1)), TUESDAY_MORNING, SETUP.copy(sims = SETUP.sims.take(1)), full = true)

    @Test fun homeSimNoRole() = home("sims-no-role", CONFIG, TUESDAY_MORNING, SETUP.copy(sims = SETUP.sims + NEW_SIM), full = true)

    @Test fun homeProblemSim() = home("18-problem-sim", CONFIG, TUESDAY_EVENING, SETUP.copy(sims = SETUP.sims + NEW_SIM), full = true)

    @Test fun homeProblemCaller() = home("18-problem-caller", CONFIG, TUESDAY_EVENING, check = JANA_GONE, full = true)

    @Test fun homeProblemCallers() = home("18-problem-callers", CONFIG, TUESDAY_EVENING, check = JANA_GONE, labels = listOf("Family"))

    @Test fun homeProblemsBoth() = home("18-problems-both", CONFIG, TUESDAY_EVENING, SETUP.copy(sims = SETUP.sims + NEW_SIM), check = JANA_GONE, full = true)

    @Composable
    private fun Rules(config: Config = CONFIG, labels: List<String>? = LABELS, snackbar: SnackbarHostState = remember { SnackbarHostState() }) =
        RulesScreen(config, TUESDAY_EVENING, labels, 0, CHECK, {}, CONTACT_OF, snackbar, {}, {}, {}, {}, {})

    @Test fun rules() = render("rules", full = true) { Rules() }

    @Test fun rulesMany() = render("rules-many", full = true) { Rules(CONFIG.copy(rules = MANY_RULES)) }

    @Test fun rulesSpans() = render("rules-spans", full = true) { Rules(CONFIG.copy(rules = SPAN_RULES + CONFIG.rules)) }

    @Test fun ruleSpan() = render("rule-span", full = true) { Rule(edit(0, CONFIG.copy(rules = SPAN_RULES + CONFIG.rules)), CONFIG.copy(rules = SPAN_RULES + CONFIG.rules)) }

    @Test fun ruleSpanPending() = render("rule-span-pending", full = true) { Rule(edit(1, CONFIG.copy(rules = SPAN_RULES + CONFIG.rules)), CONFIG.copy(rules = SPAN_RULES + CONFIG.rules)) }

    @Test fun rulesNone() = render("rules-none") { Rules(CONFIG.copy(rules = emptyList()), emptyList()) }

    @Test fun rulesSwipe() = render("rules-swipe", act = {
        compose.onNodeWithText("+420 800 100 200").performTouchInput {
            down(center)
            moveBy(Offset(-40f, 0f))
            moveBy(Offset(-360f, 0f))
        }
    }) { Rules() }

    @Test fun rulesUndo() = render("rules-undo") {
        val snackbar = remember { SnackbarHostState() }
        val message = stringResource(R.string.rule_deleted)
        val undo = stringResource(R.string.undo)
        LaunchedEffect(Unit) { snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Indefinite) }
        Rules(CONFIG.copy(rules = CONFIG.rules.filterIndexed { i, _ -> i != 3 }), snackbar = snackbar)
    }

    private fun chooseLabel() {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(resources.getString(R.string.add_label)))
        compose.onNodeWithText(resources.getString(R.string.add_label)).performClick()
    }

    @Test fun rulesLabels() = render("rules-labels", act = ::chooseLabel) { Rules() }

    @Test fun rulesNoLabels() = render("rules-no-labels", act = ::chooseLabel) { Rules(labels = emptyList()) }

    @Composable
    private fun Rule(draft: RuleDraft, config: Config = CONFIG) = RuleScreen(config, draft, TUESDAY_EVENING, 0, CHECK, CONTACT_OF, {}, {}, {}, {}, {})

    private fun edit(index: Int, config: Config = CONFIG) = RuleDraft(config.rules[index], config.rules[index])

    @Test fun ruleNumberOfContact() = render("rule-0-number-of-contact") { Rule(edit(0)) }

    @Test fun ruleContact() = render("rule-1-contact") { Rule(edit(1)) }

    @Test fun ruleNumber() = render("rule-2-number-own-hours") { Rule(edit(2)) }

    @Test fun ruleBlocked() = render("rule-3-number-blocked") { Rule(edit(3)) }

    @Test fun ruleLabel() = render("rule-4-label") { Rule(edit(4)) }

    @Test fun ruleContactShadowed() = render("rule-5-contact-shadowed") { Rule(edit(5)) }

    @Test fun ruleContacts() = render("rule-6-all-contacts") { Rule(edit(6)) }

    @Test fun ruleLabelShadowed() = render("rule-7-label-shadowed") { Rule(edit(7)) }

    @Test fun ruleUnknown() = render("rule-8-unknown", full = true) { Rule(edit(8)) }

    @Test fun ruleContactGone() = render("rule-9-contact-gone") {
        val config = CONFIG.copy(rules = CONFIG.rules + CallerRule(Callers.Contact("gone", "Pavel Malý"), CallerKind.BLOCKED, id = 300))
        Rule(edit(9, config), config)
    }

    @Test fun ruleNew() = render("rule-new-contact") { Rule(RuleDraft(TOMAS, TOMAS)) }

    @Test fun ruleNewNumber() = render("rule-new-contact-number") {
        Rule(RuleDraft(TOMAS, TOMAS.copy(callers = Callers.Number("+420 222 333 444"), kind = CallerKind.WORK)))
    }

    @Test fun ruleDiscard() = render("rule-discard", act = { compose.onNodeWithContentDescription(resources.getString(R.string.close)).performClick() }) {
        Rule(edit(2).let { it.copy(rule = it.rule.copy(hours = listOf(Weekly(WEEKDAYS, listOf(interval(9, 0, 17, 0)))))) })
    }

    @Test fun ruleDiscardNew() = render("rule-discard-new", act = { compose.onNodeWithContentDescription(resources.getString(R.string.close)).performClick() }) {
        Rule(RuleDraft(TOMAS, TOMAS))
    }

    @Test fun ruleMenu() = render("rule-menu", act = { compose.onNodeWithContentDescription(resources.getString(R.string.more)).performClick() }) { Rule(edit(1)) }

    @Test fun hoursOwn() = render("hours-own") {
        OwnHoursScreen("Jana Nováková", CONFIG.rules[2].hours, {}, {})
    }

    @Composable
    private fun Sims() = SimsScreen(CONFIG.copy(sims = CONFIG.sims + REMOVED), SETUP.copy(sims = SETUP.sims + NEW_SIM), {}, {})

    @Test fun sims() = render("sims") { Sims() }

    @Test fun simsOff() = render("sims-off") { SimsScreen(CONFIG.copy(enabled = false, sims = CONFIG.sims + REMOVED), SETUP.copy(sims = SETUP.sims + NEW_SIM), {}, {}) }

    @Test fun simsRemoved() = render("sims-removed", act = {
        compose.onNodeWithText(resources.getQuantityString(R.plurals.sims_removed, 1, 1)).performClick()
    }) { Sims() }

    @Test fun sim() = render("sim") { SimScreen(CONFIG, SETUP.sims, 2, {}, {}) }

    @Test fun simNew() = render("sim-new") { SimScreen(CONFIG, SETUP.sims.take(1) + NEW_SIM, NEW_SIM.subId, {}, {}) }

    @Test fun simRemoved() = render("sim-removed") { SimScreen(CONFIG.copy(sims = CONFIG.sims + REMOVED), SETUP.sims, REMOVED.subId, {}, {}) }

    @Test fun timePicker() = render("time-picker") {
        OwnHoursScreen("Jana Nováková", CONFIG.rules[2].hours, {}, {})
        TimeDialog(stringResource(R.string.span_start), LocalTime.of(12, 30), {}) {}
    }

    @Composable
    private fun Calls(journal: Journal = JOURNAL, snackbar: SnackbarHostState = remember { SnackbarHostState() }) =
        CallsScreen(journal, TUESDAY_EVENING, simDescriber(SETUP.sims, CONFIG.sims), snackbar, {}, {}, {})

    @Test fun calls() = render("calls") { Calls() }

    @Test fun callsFull() = render("calls-full", full = true) { Calls() }

    @Test fun callsScrolled() = render("calls-scrolled", act = {
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp(startY = bottom - 100f, endY = bottom - 1300f) }
    }) { Calls() }

    @Test fun callsDetails() = render("calls-details", act = {
        compose.onAllNodesWithText("Petr Dvořák")[0].performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(resources.getString(R.string.number_withheld)))
        compose.onNodeWithText(resources.getString(R.string.number_withheld)).performClick()
    }) { Calls() }

    @Test fun callsSwipe() = render("calls-swipe", act = {
        compose.onAllNodesWithText("Telemarketing")[0].performTouchInput {
            down(center)
            moveBy(Offset(40f, 0f))
            moveBy(Offset(420f, 0f))
        }
    }) { Calls() }

    @Test fun callsUndo() = render("calls-undo") {
        val snackbar = remember { SnackbarHostState() }
        val message = stringResource(R.string.call_deleted)
        val undo = stringResource(R.string.undo)
        LaunchedEffect(Unit) { snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Indefinite) }
        Calls(JOURNAL.copy(calls = JOURNAL.calls.drop(1)), snackbar)
    }

    @Test fun callsMenu() = render("calls-menu", act = { compose.onNodeWithContentDescription(resources.getString(R.string.more)).performClick() }) { Calls() }

    @Test fun callsNone() = render("calls-none") { Calls(JOURNAL.copy(calls = emptyList())) }

    @Test fun callsCleared() = render("calls-cleared") {
        val snackbar = remember { SnackbarHostState() }
        val message = stringResource(R.string.calls_cleared)
        val undo = stringResource(R.string.undo)
        LaunchedEffect(Unit) { snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Indefinite) }
        Calls(JOURNAL.copy(calls = emptyList()), snackbar)
    }

    @Test fun icons() = render("icons", full = true) {
        val glyphs = listOf(R.drawable.ic_rejecting, R.drawable.ic_ringing, R.drawable.ic_not_screening)
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Launchers clip the 108 dp layers to their middle 72 dp, so an icon of size s shows the layers at 1.5 s.
            val masks = listOf(CircleShape, RoundedCornerShape(30), RoundedCornerShape(50, 50, 15, 50))
            listOf(
                Brush.linearGradient(listOf(Color(0xFFEDE6D8), Color(0xFFD9DEE4))),
                Brush.linearGradient(listOf(Color(0xFF15181C), Color(0xFF2C3238))),
                Brush.linearGradient(listOf(Color(0xFF3B7A57), Color(0xFFE9A23B), Color(0xFF2F5D8A), Color(0xFFF2F0E6), Color(0xFF8A3B5D))),
            ).forEach { wallpaper ->
                Column(Modifier.background(wallpaper).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(72.dp, 48.dp).forEach { size ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            masks.forEach { shape ->
                                Box(Modifier.size(size).clip(shape).background(colorResource(R.color.ic_launcher_background)), contentAlignment = Alignment.Center) {
                                    Icon(painterResource(R.drawable.ic_launcher_foreground), null, tint = Color.Unspecified, modifier = Modifier.requiredSize(size * 1.5f))
                                }
                            }
                            Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                Icon(
                                    painterResource(R.drawable.ic_launcher_foreground),
                                    null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.requiredSize(size * 1.5f),
                                )
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CallerKind.entries.forEach { KindMark(it) }
                CallerKind.entries.forEach { KindMark(it, 20.dp) }
            }
            listOf(48.dp, 24.dp, 18.dp).forEach { size ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(Color.Black to Color.White, Color.White to Color.Black).forEach { (back, front) ->
                        Row(Modifier.background(back).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            glyphs.forEach { Icon(painterResource(it), null, tint = front, modifier = Modifier.size(size)) }
                        }
                    }
                }
            }
            Row(Modifier.background(Color(0xFF101114)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                glyphs.forEach {
                    val lit = it == R.drawable.ic_rejecting
                    Box(Modifier.size(56.dp).background(if (lit) Color(0xFFADC6FF) else Color(0xFF2E3036), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(painterResource(it), null, tint = if (lit) Color(0xFF102F60) else Color(0xFFE3E2E6), modifier = Modifier.size(24.dp))
                    }
                }
            }
            listOf(Color.Black to Color.White, Color(0xFFF2F2F2) to Color.Black).forEach { (back, front) ->
                Column(Modifier.background(back)) {
                    glyphs.forEach { StatusBar(it, front) }
                }
            }
        }
    }

    /** A status bar with [icon] among the clock and mocked system icons, at their real size. */
    @Composable
    private fun StatusBar(icon: Int, color: Color) = Row(
        Modifier.size(379.dp, 28.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("19:40", color = color, fontSize = 14.sp)
        Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f))
        Canvas(Modifier.size(16.dp)) {
            drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, color)
        }
        Canvas(Modifier.size(18.dp)) {
            drawArc(color, 225f, 90f, useCenter = true, topLeft = Offset(0f, size.height * 0.15f), size = Size(size.width, size.width))
        }
        Canvas(Modifier.size(10.dp, 17.dp)) {
            drawRoundRect(color, Offset(0f, size.height * 0.1f), Size(size.width, size.height * 0.9f), CornerRadius(2.dp.toPx()))
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants() = listOf("en-notnight-1", "en-night-1", "en-notnight-1.3", "cs-notnight-1", "cs-night-1", "cs-notnight-1.3")

        private val WEEKDAYS = setOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY)
        private fun interval(start: Int, startMinute: Int, end: Int, endMinute: Int) = Interval(LocalTime.of(start, startMinute), LocalTime.of(end, endMinute))

        val CONFIG = Config(
            sims = listOf(SimCard(1, SimRole.MIXED), SimCard(2, SimRole.WORK, number = "+420 605 111 222")),
            enabled = true,
            hours = listOf(
                HourRule(Weekly(WEEKDAYS, listOf(interval(8, 0, 12, 0), interval(12, 30, 16, 30))), id = 11),
                HourRule(Weekly(setOf(FRIDAY), listOf(interval(8, 0, 13, 0))), id = 12),
                HourRule(Weekly(setOf(SUNDAY), listOf(interval(22, 0, 2, 0))), id = 13),
            ),
            rules = listOf(
                CallerRule(Callers.Number("+420 233 444 555"), CallerKind.WORK),
                CallerRule(Callers.Contact("jana", "Jana Nováková"), CallerKind.PERSONAL),
                CallerRule(Callers.Number("+420 603 555 010"), CallerKind.WORK_OWN_HOURS, listOf(Weekly(setOf(SATURDAY), listOf(interval(10, 0, 12, 0))))),
                CallerRule(Callers.Number("+420 800 100 200"), CallerKind.BLOCKED),
                CallerRule(Callers.Label("Clients"), CallerKind.WORK),
                CallerRule(Callers.Contact("petr", "Petr Dvořák"), CallerKind.WORK_OWN_HOURS),
                CallerRule(Callers.Contacts, CallerKind.PERSONAL),
                CallerRule(Callers.Label("Former clients"), CallerKind.BLOCKED),
                CallerRule(Callers.Unknown, CallerKind.WORK_OWN_HOURS, listOf(Weekly(WEEKDAYS + FRIDAY, listOf(interval(9, 0, 15, 0))))),
            ).mapIndexed { i, rule -> rule.copy(id = i + 1L) },
            nextId = 40,
        )

        /** [CONFIG] with [once] rules above its weekly ones. */
        fun Config.withOnce(vararg once: HourRule) = copy(hours = once.toList() + hours)
        val DIGITS_MATCH = { a: String, b: String -> a.filter(Char::isDigit) == b.filter(Char::isDigit) }
        /**
         * Jana has a mobile and a work number and is labeled Family; Petr, labeled Clients, is saved as Petr Dvořák (Acme)
         * by now; Eva has no number; Tomáš, who has no rule, has two numbers.
         */
        val CONTACTS = mapOf(
            "jana" to RuleContact("jana", "Jana Nováková", listOf(ContactNumber("+420 777 123 456", "Mobile"), ContactNumber("+420 233 444 555", "Work"))),
            "petr" to RuleContact("petr", "Petr Dvořák (Acme)", listOf(ContactNumber("+420 731 222 333", "Work"))),
            "eva" to RuleContact("eva", "Eva Malá", emptyList()),
            "tomas" to RuleContact("tomas", "Tomáš Beneš", listOf(ContactNumber("+420 608 111 222", "Mobile"), ContactNumber("+420 222 333 444", "Work"))),
        )
        val TOMAS = CallerRule(Callers.Contact("tomas", "Tomáš Beneš"), CallerKind.PERSONAL)
        val CONTACT_OF: suspend (Callers) -> RuleContact? = { callers ->
            when (callers) {
                is Callers.Contact -> CONTACTS[callers.key]
                is Callers.Number -> CONTACTS.values.find { contact -> contact.numbers.any { DIGITS_MATCH(it.number, callers.number) } }
                else -> null
            }
        }
        val CALLER = { number: String ->
            when {
                CONTACTS.getValue("jana").numbers.any { DIGITS_MATCH(it.number, number) } -> Caller(known = true, contacts = setOf("jana"), labels = setOf("Family"))
                CONTACTS.getValue("petr").numbers.any { DIGITS_MATCH(it.number, number) } -> Caller(known = true, contacts = setOf("petr"), labels = setOf("Clients"))
                CONTACTS.getValue("tomas").numbers.any { DIGITS_MATCH(it.number, number) } -> Caller(known = true)
                else -> Caller(known = false)
            }
        }
        val CHECK: suspend (List<CallerRule>) -> RulesCheck = { rules ->
            RulesCheck(CONTACTS, unreachable(rules, CALLER, { key -> CONTACTS[key]?.numbers.orEmpty().map { it.number } }, DIGITS_MATCH))
        }
        val LABELS = listOf("Clients", "Family", "Former clients", "Suppliers")

        /** [CHECK] once Jana, whose rule lets her ring, is gone from the contacts. */
        val JANA_GONE: suspend (List<CallerRule>) -> RulesCheck = { rules -> RulesCheck(CONTACTS - "jana", CHECK(rules).shadows) }
        val NEW_SIM = Sim(5, slot = 2, carrier = "O2 CZ", number = null)
        val REMOVED = SimCard(3, SimRole.WORK, number = "+420 605 000 333", carrier = "O2 CZ")
        val SETUP = Setup(
            screening = true,
            access = true,
            sims = listOf(Sim(1, slot = 0, carrier = "Vodafone CZ", number = "+420 731 000 111"), Sim(2, slot = 1, carrier = "T-Mobile CZ", number = null)),
        )
        val TUESDAY_MORNING: LocalDateTime = LocalDateTime.of(2026, 10, 6, 10, 15)
        val TUESDAY_EVENING: LocalDateTime = LocalDateTime.of(2026, 10, 6, 19, 40)

        val FRIDAY_AFTERNOON: LocalDateTime = LocalDateTime.of(2026, 10, 9, 15, 0)

        /**
         * In the order that decides: a break taken on Tuesday morning, an evening of overtime on Wednesday for an
         * expected call, an hour on Thursday unavailable above the same hour available, which never applies, overtime
         * during Friday's working hours, which changes nothing, and an evening of overtime above a vacation next week.
         */
        val ONCE = listOf(
            HourRule(Once(TUESDAY_MORNING.withHour(10).withMinute(0), TUESDAY_MORNING.withHour(12).withMinute(0), false), id = 25),
            HourRule(Once(LocalDateTime.of(2026, 10, 7, 17, 0), LocalDateTime.of(2026, 10, 7, 20, 0), true), id = 26),
            HourRule(Once(LocalDateTime.of(2026, 10, 8, 13, 0), LocalDateTime.of(2026, 10, 8, 14, 0), false), id = 23),
            HourRule(Once(LocalDateTime.of(2026, 10, 8, 13, 0), LocalDateTime.of(2026, 10, 8, 14, 0), true), id = 24),
            HourRule(Once(LocalDateTime.of(2026, 10, 9, 9, 0), LocalDateTime.of(2026, 10, 9, 11, 0), true), id = 27),
            HourRule(Once(LocalDateTime.of(2026, 10, 14, 18, 0), LocalDateTime.of(2026, 10, 14, 20, 0), true), id = 22),
            HourRule(Once(LocalDateTime.of(2026, 10, 12, 0, 0), LocalDateTime.of(2026, 10, 17, 0, 0), false), id = 21),
        )

        /** Five more numbers that always ring before the usual rules, and two contacts after them. */
        val MANY_RULES = (1..5).map { CallerRule(Callers.Number("+420 777 000 10$it"), CallerKind.PERSONAL, id = 200L + it) } + CONFIG.rules +
            CallerRule(Callers.Contact("gone", "Pavel Malý"), CallerKind.BLOCKED, id = 300) + CallerRule(Callers.Contact("eva", "Eva Malá"), CallerKind.WORK, id = 301)

        /** Work calls allowed from Tuesday at ten until the user switches back. */
        val SWITCHED = HourRule(Once(TUESDAY_MORNING.withHour(10).withMinute(0), null, available = true), id = 30)

        /** A typical week: the exceptions above weekdays with a lunch pause, a short Friday, and a Sunday night. */
        val HOURS = CONFIG.withOnce(*ONCE.toTypedArray())

        /** A number that rings until 21:00 on Tuesday, and contacts that ring on Saturday evening. */
        val SPAN_RULES = listOf(
            CallerRule(Callers.Number("+420 777 888 999"), CallerKind.PERSONAL, until = TUESDAY_EVENING.withHour(21).withMinute(0), id = 101),
            CallerRule(Callers.Contacts, CallerKind.PERSONAL, from = LocalDateTime.of(2026, 10, 10, 18, 0), until = LocalDateTime.of(2026, 10, 10, 23, 0), id = 102),
            CallerRule(Callers.Label("Clients"), CallerKind.BLOCKED, from = LocalDateTime.of(2026, 10, 17, 0, 0), id = 103),
        )

        private fun epoch(time: LocalDateTime) = time.atZone(ZoneId.of("Europe/Prague")).toInstant().toEpochMilli()

        private fun call(at: LocalDateTime, number: String, name: String?, decision: Decision, rule: Callers? = null) =
            ScreenedCall(epoch(at), number, name, subId = 2, decision, rule)

        private fun tuesday(time: String) = TUESDAY_MORNING.with(LocalTime.parse(time))
        private fun period(start: LocalDateTime, vararg duties: Duty) = Period(epoch(start), duties.toList())
        private val PETR = Callers.Label("Clients")
        private val TELEMARKETING = Callers.Number("+420 800 100 200")

        /** The periods of CONFIG's hours from Friday afternoon to Tuesday evening, with a break on Monday morning. */
        val JOURNAL = Journal(
            calls = listOf(
                call(tuesday("19:15"), "+420 731 222 333", "Petr Dvořák", Decision.OFF_DUTY, PETR),
                call(tuesday("18:02"), "+420 800 100 200", "Telemarketing", Decision.BLOCKED, TELEMARKETING),
                call(tuesday("17:02"), "+420 724 600 700", "Martin Král", Decision.OFF_DUTY),
                call(tuesday("06:50"), "", null, Decision.OUTSIDE_OWN_HOURS, Callers.Unknown),
                call(tuesday("21:15").minusDays(1), "+420 731 222 333", "Petr Dvořák", Decision.OFF_DUTY, PETR),
                call(tuesday("14:05").minusDays(1), "+420 800 100 200", "Telemarketing", Decision.BLOCKED, TELEMARKETING),
                call(tuesday("12:10").minusDays(1), "+420 731 222 333", "Petr Dvořák", Decision.OFF_DUTY, PETR),
                call(tuesday("11:20").minusDays(1), "+420 724 600 700", "Martin Král", Decision.BREAK),
                call(tuesday("10:12").minusDays(3), "+420 602 777 888", "Ondřej Svoboda", Decision.OFF_DUTY),
                call(tuesday("18:05").minusDays(4), "+420 731 222 333", "Petr Dvořák", Decision.OFF_DUTY, PETR),
            ),
            periods = listOf(
                period(tuesday("13:00").minusDays(4), Duty.OFF),
                period(tuesday("22:00").minusDays(2), Duty.WORK),
                period(tuesday("02:00").minusDays(1), Duty.OFF),
                period(tuesday("08:00").minusDays(1), Duty.WORK),
                period(tuesday("10:00").minusDays(1), Duty.BREAK, Duty.OFF),
                period(tuesday("12:30").minusDays(1), Duty.WORK),
                period(tuesday("16:30").minusDays(1), Duty.OFF),
                period(tuesday("08:00"), Duty.WORK),
                period(tuesday("12:00"), Duty.OFF),
                period(tuesday("12:30"), Duty.WORK),
                period(tuesday("16:30"), Duty.OFF),
            ),
        )

        /** The journal as it was at [now]. */
        fun journalAt(now: LocalDateTime) = JOURNAL.copy(calls = JOURNAL.calls.filter { it.at <= epoch(now) }, periods = JOURNAL.periods.filter { it.start <= epoch(now) })
    }
}
