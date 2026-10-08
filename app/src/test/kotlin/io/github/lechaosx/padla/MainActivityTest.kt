package io.github.lechaosx.padla

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric.buildActivity
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class MainActivityTest {
    @get:org.junit.Rule
    val compose = createEmptyComposeRule()

    private val sims = listOf(Sim(1, slot = 0, carrier = "Vodafone CZ", number = null), Sim(2, slot = 1, carrier = "O2 CZ", number = null))

    private fun shows(text: String) = compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `the notification about new SIM cards opens them`() {
        buildActivity(MainActivity::class.java, RuntimeEnvironment.getApplication().newSimsIntent(sims)).setup()

        shows("SIM cards")
    }

    @Test
    fun `the notification about new SIM cards opens them in an open Padla`() {
        val padla = buildActivity(MainActivity::class.java).setup()
        shows("Working hours")

        padla.newIntent(RuntimeEnvironment.getApplication().newSimsIntent(sims))

        shows("SIM cards")
    }
}
