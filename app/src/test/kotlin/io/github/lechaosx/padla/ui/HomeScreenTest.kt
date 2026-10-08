package io.github.lechaosx.padla.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation3.runtime.NavKey
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.SimCard
import io.github.lechaosx.padla.SimRole
import io.github.lechaosx.padla.toggle
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONFIG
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

    private fun home(config: Config, setup: Setup = SETUP, journal: Journal = journalAt(TUESDAY_EVENING)) = compose.setContent {
        PadlaTheme { HomeScreen(config, journal, setup, TUESDAY_EVENING, false, false, {}, {}, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, navigated::add) }
    }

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
            PadlaTheme { HomeScreen(config, journalAt(TUESDAY_EVENING), SETUP, TUESDAY_EVENING, false, false, {}, {}, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, navigated::add) }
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
            PadlaTheme { HomeScreen(CONFIG, journalAt(TUESDAY_EVENING), SETUP, now, false, false, {}, {}, {}, {}, {}, {}, {}, remember { SnackbarHostState() }, navigated::add) }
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
    fun `the setup step opens the new SIM`() {
        home(CONFIG.copy(sims = CONFIG.sims.take(1)), SETUP.copy(sims = SETUP.sims.take(1) + NEW_SIM))

        compose.onNodeWithText("SIM 2 · O2 CZ").performClick()

        assertEquals(listOf<NavKey>(SimDetail(NEW_SIM.subId)), navigated)
    }
}
