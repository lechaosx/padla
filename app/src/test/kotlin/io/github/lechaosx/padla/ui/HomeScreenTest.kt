package io.github.lechaosx.padla.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation3.runtime.NavKey
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.SimCard
import io.github.lechaosx.padla.SimRole
import io.github.lechaosx.padla.toggle
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONFIG
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.JANA_GONE
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.HOURS
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.NEW_SIM
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.SETUP
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.TUESDAY_EVENING
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.journalAt
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class HomeScreenTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private val navigated = mutableListOf<NavKey>()

    private val actions = mutableListOf<String>()

    private fun home(
        config: Config,
        setup: Setup = SETUP,
        journal: Journal = journalAt(TUESDAY_EVENING),
        deniedForGood: Boolean = false,
        checkOf: suspend (List<CallerRule>) -> RulesCheck? = { null },
        contactLabels: List<String>? = null,
    ) = compose.setContent {
        PadlaTheme {
            HomeScreen(
                config, journal, setup, true, TUESDAY_EVENING, deniedForGood, {}, {},
                onScreening = { actions += "role" },
                onAccess = { actions += "permissions" },
                onSettings = { actions += "settings" },
                snackbar = remember { SnackbarHostState() },
                navigate = navigated::add,
                checkOf = checkOf,
                contactLabels = contactLabels,
            )
        }
    }

    private fun warns(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `the working hours section is a preview that opens its screen, with a line on the exceptions`() {
        home(HOURS)
        val list = compose.onNode(hasScrollAction())

        list.performScrollToNode(hasText("Next exception Wed", substring = true))
        compose.onNodeWithText("Next exception Wed", substring = true).performClick()

        assertEquals(listOf<NavKey>(Hours()), navigated)
    }

    @Test
    fun `using the toggle keeps the sections below the state in place`() {
        var config by mutableStateOf(CONFIG)
        compose.setContent {
            PadlaTheme { HomeScreen(config, journalAt(TUESDAY_EVENING), SETUP, true, TUESDAY_EVENING, false, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, navigated::add) }
        }
        fun callers() = compose.onNodeWithText("Callers").fetchSemanticsNode().positionInRoot.y

        val before = callers()
        config = config.toggle(TUESDAY_EVENING, Duty.OFF)
        compose.waitForIdle()

        assertEquals(before, callers())
    }

    @Test
    fun `a change of state by the working hours keeps the sections below the state in place`() {
        var now by mutableStateOf(TUESDAY_EVENING.withHour(16).withMinute(20))
        compose.setContent {
            PadlaTheme { HomeScreen(CONFIG, journalAt(TUESDAY_EVENING), SETUP, true, now, false, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, navigated::add) }
        }
        fun callers() = compose.onNodeWithText("Callers").fetchSemanticsNode().positionInRoot.y

        val before = callers()
        now = TUESDAY_EVENING.withHour(16).withMinute(40)
        compose.waitForIdle()

        assertEquals(before, callers())
    }

    @Test
    fun `the callers section opens its screen`() {
        home(CONFIG)

        compose.onNodeWithText("Callers").performClick()

        assertEquals(listOf<NavKey>(Rules), navigated)
    }

    @Test
    fun `a caller whose rule lets them ring and who is gone from the contacts is a warning in the callers preview`() {
        home(CONFIG, checkOf = JANA_GONE)

        warns("Jana Nováková is missing from contacts")
    }

    @Test
    fun `several lost callers are one warning`() {
        home(CONFIG, checkOf = JANA_GONE, contactLabels = listOf("Family"))

        warns("2 callers are missing from contacts")
    }

    @Test
    fun `lost callers are no warning while Padla is switched off`() {
        home(CONFIG.copy(enabled = false), checkOf = JANA_GONE)
        compose.waitForIdle()

        assertEquals(0, compose.onAllNodesWithText("missing from contacts", substring = true).fetchSemanticsNodes().size)
        compose.onNodeWithText("9 rules, checked from the top").assertExists()
    }

    @Test
    fun `the rejected calls section opens its screen, also without rejected calls`() {
        home(CONFIG, journal = Journal())
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Rejected calls"))

        compose.onNodeWithText("Rejected calls").performClick()

        assertEquals(listOf<NavKey>(Calls), navigated)
    }

    @Test
    fun `the SIM cards section opens its screen`() {
        home(CONFIG)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("SIM cards"))

        compose.onNodeWithText("SIM cards").performClick()

        assertEquals(listOf<NavKey>(Sims), navigated)
    }

    @Test
    fun `without call screening, the hero's button asks for it`() {
        home(CONFIG, SETUP.copy(screening = false))

        compose.onNodeWithText("Allow").performClick()

        assertEquals(listOf("role"), actions)
    }

    @Test
    fun `call screening refused for good opens the settings`() {
        home(CONFIG, SETUP.copy(screening = false), deniedForGood = true)

        compose.onNodeWithText("Open settings").performClick()

        assertEquals(listOf("settings"), actions)
    }

    @Test
    fun `without the phone and contacts, the hero's button asks for them`() {
        home(CONFIG, SETUP.copy(access = false, sims = emptyList()))
        compose.onNodeWithText("Allow").performClick()

        assertEquals(listOf("permissions"), actions)
    }

    @Test
    fun `the phone and contacts denied for good open the app settings`() {
        home(CONFIG, SETUP.copy(access = false, sims = emptyList()), deniedForGood = true)

        compose.onNodeWithText("Open settings").performClick()

        assertEquals(listOf("settings"), actions)
    }

    @Test
    fun `Choose SIM roles opens the SIM cards while several SIMs are Personal`() {
        home(CONFIG.copy(sims = listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.PERSONAL))), SETUP)

        compose.onNodeWithText("Choose SIM roles").performClick()

        assertEquals(listOf<NavKey>(Sims), navigated)
    }

    @Test
    fun `Choose SIM roles opens the only SIM`() {
        home(CONFIG.copy(sims = listOf(SimCard(2, SimRole.PERSONAL))), SETUP.copy(sims = SETUP.sims.drop(1)))

        compose.onNodeWithText("Choose SIM roles").performClick()

        assertEquals(listOf<NavKey>(SimDetail(2)), navigated)
    }

    @Test
    fun `Choose SIM roles opens the SIM without a role before the Personal ones`() {
        home(CONFIG.copy(sims = listOf(SimCard(1, SimRole.PERSONAL))), SETUP.copy(sims = SETUP.sims.take(1) + NEW_SIM))

        compose.onNodeWithText("Choose SIM roles").performClick()

        assertEquals(listOf<NavKey>(SimDetail(NEW_SIM.subId)), navigated)
    }

    @Test
    fun `switching Padla on or off while it is Inactive keeps the sections below the hero in place`() {
        var config by mutableStateOf(CONFIG.copy(sims = listOf(SimCard(1, SimRole.PERSONAL), SimCard(2, SimRole.PERSONAL))))
        var setUp by mutableStateOf(true)
        compose.setContent {
            PadlaTheme { HomeScreen(config, journalAt(TUESDAY_EVENING), SETUP, setUp, TUESDAY_EVENING, false, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, navigated::add) }
        }
        fun callers() = compose.onNodeWithText("Callers").fetchSemanticsNode().positionInRoot.y
        val before = callers()

        config = config.copy(enabled = false)
        compose.waitForIdle()
        assertEquals(before, callers())

        setUp = false
        compose.waitForIdle()
        assertEquals(before, callers())
    }
}
