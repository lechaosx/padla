package io.github.lechaosx.padla.ui

import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.lechaosx.padla.MainActivity
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.SimRole
import io.github.lechaosx.padla.newSimsIntent
import io.github.lechaosx.padla.simCards
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.CONFIG
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.NEW_SIM
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.REMOVED
import io.github.lechaosx.padla.ui.ScreenRenders.Companion.SETUP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class SimsScreenTest {
    @get:org.junit.Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun `the preview names each SIM in the phone by its slot and carrier, with its number if known, and its role or that it has none yet`() {
        val cards = simCards(CONFIG.sims.drop(1) + REMOVED, SETUP.sims + NEW_SIM)

        assertEquals(
            listOf(
                SimLine(null, "SIM 1 · Vodafone CZ", "+420 731 000 111", "No role yet"),
                SimLine(SimRole.WORK, "SIM 2 · T-Mobile CZ", "+420 605 111 222", "Work"),
                SimLine(null, "SIM 3 · O2 CZ", null, "No role yet"),
            ),
            context.simLines(cards),
        )
    }

    @Test
    fun `a SIM opens its screen, also one out of the phone`() {
        val opened = mutableListOf<Int>()
        compose.setContent { PadlaTheme { SimsScreen(CONFIG.copy(sims = CONFIG.sims + REMOVED), SETUP.sims, opened::add, {}) } }

        compose.onNodeWithText("SIM 2 · T-Mobile CZ").performClick()
        compose.onNodeWithText("1 removed SIM card").performClick()
        compose.onNodeWithText("SIM · O2 CZ").performClick()

        assertEquals(listOf(2, REMOVED.subId), opened)
    }

    @Test
    fun `a SIM that is neither in the phone nor remembered leaves its screen`() {
        var left = false
        compose.setContent { PadlaTheme { SimScreen(CONFIG, SETUP.sims, NEW_SIM.subId, {}, onBack = { left = true }) } }

        compose.waitForIdle()

        assertTrue(left)
    }

    @Test
    fun `the notification about a new SIM opens it, and about several opens the SIM cards`() {
        val other = Sim(6, slot = 0, carrier = "Vodafone CZ", number = null)

        assertEquals(SimDetail(NEW_SIM.subId), context.newSimsIntent(listOf(NEW_SIM)).destination())
        assertEquals(Sims, context.newSimsIntent(listOf(other, NEW_SIM)).destination())
        assertEquals(null, Intent(context, MainActivity::class.java).destination())
    }
}
