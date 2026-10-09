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

    /** The line that introduces the caller rules on their screen. */
    private val intro = "The first rule that matches a caller decides."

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

    /** The intent of tapping the notification that needs attention for [problems]. */
    private fun tapped(vararg problems: Problem): Intent {
        val app = RuntimeEnvironment.getApplication()
        app.createChannels()
        app.showAttention(problems.toList())
        return shadowOf(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single { it.channelId == "attention" }.contentIntent).savedIntent
    }

    @Test
    fun `the notification about new SIM cards opens them`() {
        open(tapped(Problem.NewSims(sims)))

        shows("SIM cards")
    }

    @Test
    fun `the notification about new SIM cards opens them in an open Padla`() {
        val padla = open()
        shows("Working hours")

        padla.newIntent(tapped(Problem.NewSims(sims)))

        shows("SIM cards")
    }

    @Test
    fun `the notification about problems on different screens opens the main screen in an open Padla`() {
        val padla = open()
        shows("Callers")
        compose.onNodeWithText("Callers").performClick()
        shows(intro)

        padla.newIntent(tapped(Problem.NewSims(sims), Problem.LostCallers(listOf(Callers.Contact("jana", "Jana")))))

        compose.waitUntil(10_000) { compose.onAllNodesWithText(intro).fetchSemanticsNodes().isEmpty() }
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
