package io.github.lechaosx.padla

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Intent
import android.os.Process
import android.telephony.SubscriptionManager
import android.view.ViewGroup
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.platform.findViewTreeCompositionContext
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric.buildActivity
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowRoleManager
import org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class MainActivityTest {
    @get:org.junit.Rule
    val compose = createEmptyComposeRule()

    private val sims = listOf(Sim(1, slot = 0, carrier = "Vodafone CZ", number = null), Sim(2, slot = 1, carrier = "O2 CZ", number = null))

    private val compositions = mutableListOf<Recomposer>()

    private fun open(intent: Intent? = null): ActivityController<MainActivity> = buildActivity(MainActivity::class.java, intent).setup().also {
        compositions += it.get().findViewById<ViewGroup>(android.R.id.content).getChildAt(0).findViewTreeCompositionContext() as Recomposer
    }

    // Padla's coroutines run on this test's dispatcher, which stops with the test, while the stores and the refresh lock
    // they hold are process-wide: a write or refresh left unfinished would block every later test.
    @After
    fun finishPadlasWork() {
        compositions.forEach { it.cancel() }
        compose.waitUntil(10_000) { compositions.all { it.currentState.value == Recomposer.State.ShutDown } }
    }

    private fun shows(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** The intent of tapping the notification that needs attention for [causes]. */
    private fun tapped(vararg causes: Cause): Intent {
        val app = RuntimeEnvironment.getApplication()
        app.createChannels()
        app.showAttention(causes.toList())
        return shadowOf(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single().contentIntent).savedIntent
    }

    private fun <T> await(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    @Test
    fun `the notification about new SIM cards opens them`() {
        open(tapped(Cause.NewSims(sims)))

        shows("SIM cards")
    }

    @Test
    fun `the notification about new SIM cards opens them in an open Padla`() {
        val padla = open()
        shows("Working hours")

        padla.newIntent(tapped(Cause.NewSims(sims)))

        shows("SIM cards")
    }

    @Test
    fun `opening Padla from the notification about calls it could not screen notes those calls as seen`() {
        val app = RuntimeEnvironment.getApplication()
        await { app.observed.updateData { it.copy(unscreened = listOf(100, 200)) } }
        val intent = tapped(Cause.Unscreened(listOf(100)))

        open(intent)

        // A call after the notification was posted is still to be seen.
        compose.waitUntil(10_000) { await { app.observed.data.first().unscreened } == listOf(200L) }
    }

    /** A phone where Padla holds the role and access to the phone and the contacts, with one SIM card. */
    private fun phone() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(READ_PHONE_STATE, READ_CONTACTS)
        ShadowRoleManager.addRoleHolder(RoleManager.ROLE_CALL_SCREENING, app.packageName, Process.myUserHandle())
        shadowOf(app.getSystemService(SubscriptionManager::class.java)).setActiveSubscriptionInfoList(
            listOf(SubscriptionInfoBuilder.newBuilder().setId(1).setSimSlotIndex(0).setDisplayName("Vodafone CZ").buildSubscriptionInfo()),
        )
    }

    /** Switches Padla on and makes its SIM card Work, as a user finishing setup does, so that Padla starts screening. */
    private fun startScreening() {
        shows("Choose SIM roles")
        compose.onNodeWithContentDescription("Padla.").performClick()
        compose.onNodeWithText("Choose SIM roles").performClick()
        shows("Mixed")
        compose.onNodeWithText("Work").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        shows("Callers")
    }

    private fun askedToNotify(padla: ActivityController<MainActivity>) =
        shadowOf(padla.get()).lastRequestedPermission?.requestedPermissions?.toList() == listOf(POST_NOTIFICATIONS)

    // One test, as the stored configuration outlives a test: the second activity opens on what the first stored.
    @Test
    fun `Padla asks to notify when it starts screening, and not when it is opened while it already screens`() {
        phone()
        val first = open()

        startScreening()

        compose.waitUntil(5_000) { askedToNotify(first) }
        first.pause().stop().destroy()
        val second = open()
        shows("Callers")
        compose.waitForIdle()
        assertFalse(askedToNotify(second))
    }
}
